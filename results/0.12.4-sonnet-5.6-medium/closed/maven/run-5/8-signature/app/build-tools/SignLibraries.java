import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

/**
 * Build step, run by Maven once the runnable jar exists: writes libraries.json next to it, listing the libraries
 * it embeds, and signs that file in libraries.json.p7s.
 *
 * <p>Arguments: runnable jar, encrypted private key, certificate. The password of the key is read from the
 * environment variable SIGNING_PASSWORD, so that it never appears on a command line.
 */
public class SignLibraries {

    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]).toAbsolutePath();
        Path keyFile = Path.of(args[1]);
        Path certificateFile = Path.of(args[2]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // Removed first, so that a failed build leaves no list or signature of an earlier jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        PrivateKey key = readKey(keyFile, password.toCharArray());
        X509CertificateHolder certificate = (X509CertificateHolder) readPem(certificateFile);

        byte[] content = describe(jar).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] signed = sign(content, key, certificate);
        verify(content, signed, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static PrivateKey readKey(Path file, char[] password) throws Exception {
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo key;
        try {
            key = encrypted.decryptPrivateKeyInfo(
                    new JcePKCSPBEInputDecryptorProviderBuilder().setProvider(PROVIDER).build(password));
        } catch (PKCSException e) {
            System.err.println("ERROR: cannot decrypt " + file
                    + ": wrong password? It is taken from SIGNING_PASSWORD.");
            System.exit(1);
            throw e;
        }
        return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(key);
    }

    /** The JSON list of the jars that the runnable jar holds in BOOT-INF/lib. */
    private static String describe(Path jar) throws Exception {
        var hashes = new TreeMap<String, String>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (!entry.isDirectory() && entry.getName().startsWith("BOOT-INF/lib/")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        hashes.put(entry.getName().substring("BOOT-INF/lib/".length()),
                                HexFormat.of().formatHex(digest));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IOException("No embedded library found: " + jar + " is not a runnable jar");
        }
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"" + e.getKey() + "\", \"sha256\": \"" + e.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        var generator = new CMSSignedDataGenerator();
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(java.util.List.of(certificate)));
        // false: detached, the content is not copied into the signature.
        return generator.generate(new CMSProcessableByteArray(content), false).getEncoded(ASN1Encoding.DER);
    }

    /** Fails the build if the key and the certificate do not belong together. */
    private static void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws Exception {
        var signed = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate);
        for (var signer : signed.getSignerInfos().getSigners()) {
            if (!signer.verify(verifier)) {
                throw new IllegalStateException("The signature does not match the certificate");
            }
        }
    }
}
