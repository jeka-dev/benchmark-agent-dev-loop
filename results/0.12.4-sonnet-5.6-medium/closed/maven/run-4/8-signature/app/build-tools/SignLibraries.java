import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

/**
 * Build task, run by Maven once the runnable jar exists: writes libraries.json, listing the libraries
 * embedded in the jar, and libraries.json.p7s, its detached CMS signature, next to the jar.
 *
 * <p>Arguments: jar, encrypted private key, certificate. The key password is read from the environment
 * variable SIGNING_PASSWORD, so that it does not appear on a command line.
 */
public class SignLibraries {

    private static final BouncyCastleProvider BC = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // A failed build must not leave the files of an earlier jar next to the new one.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        byte[] content = describeLibraries(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, readKey(Path.of(args[1])), readCertificate(Path.of(args[2])));
        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Wrote " + list + " and " + signature.getFileName());
    }

    private static String describeLibraries(Path jar) throws Exception {
        var hashes = new TreeMap<String, String>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (var entry : zip.stream().filter(e -> !e.isDirectory() && e.getName().startsWith("BOOT-INF/lib/")).toList()) {
                String name = entry.getName().substring("BOOT-INF/lib/".length());
                try (var in = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    hashes.put(name, HexFormat.of().formatHex(hash));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IOException("No embedded libraries found: " + jar + " is not the runnable jar");
        }
        // Library file names come from Maven coordinates, which need no escaping in JSON.
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"" + e.getKey() + "\", \"sha256\": \"" + e.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static PrivateKey readKey(Path file) throws Exception {
        String password = System.getenv("SIGNING_PASSWORD");
        if (password == null) {
            password = "library-demo";
        }
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo key;
        try {
            key = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(BC).build(password.toCharArray()));
        } catch (PKCSException e) {
            System.err.println("Cannot decrypt " + file + ": wrong password? Set SIGNING_PASSWORD.");
            System.exit(1);
            throw e; // not reached
        }
        return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(key);
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        return new JcaX509CertificateConverter().setProvider(BC)
                .getCertificate((X509CertificateHolder) readPem(file));
    }

    private static Object readPem(Path file) throws IOException {
        try (PEMParser parser = new PEMParser(new FileReader(file.toFile(), StandardCharsets.US_ASCII))) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        var generator = new CMSSignedDataGenerator();
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(BC).build();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));

        // false: detached, the content is not copied into the signature.
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false)
                .toASN1Structure().getEncoded("DER");

        // Catches a key which does not belong to the certificate.
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate);
        for (SignerInformation info : new CMSSignedData(new CMSProcessableByteArray(content), der).getSignerInfos()) {
            if (!info.verify(verifier)) {
                throw new IllegalStateException("The signature does not match the certificate");
            }
        }
        return der;
    }
}
