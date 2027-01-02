import java.io.IOException;
import java.io.Reader;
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
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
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
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

/**
 * Build task run by Maven once the runnable jar exists (see pom.xml): writes libraries.json, the list of the libraries
 * embedded in the jar, and its detached CMS signature libraries.json.p7s, both next to the jar.
 *
 * <p>Arguments: jar, encrypted private key, certificate. The key's password is read from SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final BouncyCastleProvider BC = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // Removed first: a failed build must not leave the list of an earlier jar next to the new one.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        String password = System.getenv("SIGNING_PASSWORD");
        PrivateKey key = readKey(Path.of(args[1]), password != null ? password : "library-demo");
        X509CertificateHolder certificate = readPem(Path.of(args[2]), X509CertificateHolder.class);

        byte[] content = listLibraries(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, key, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.US_ASCII);
                PEMParser parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IOException(file + " does not hold the expected PEM object " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }

    private static PrivateKey readKey(Path file, String password) throws IOException, OperatorCreationException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo decrypted = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(BC).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(decrypted);
        } catch (PKCSException | IOException e) {
            System.err.println("Cannot decrypt " + file + ": wrong password? Set SIGNING_PASSWORD to the password"
                    + " of the key. (" + e.getMessage() + ")");
            System.exit(1);
            return null;
        }
    }

    /** The libraries as found in the finished jar, not as declared in the build. */
    private static String listLibraries(Path jar) throws Exception {
        TreeMap<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar")) {
                    byte[] library = zip.getInputStream(entry).readAllBytes();
                    hashes.put(name.substring(name.lastIndexOf('/') + 1),
                            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(library)));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IOException("No embedded library in " + jar + ": is it the runnable jar?");
        }
        List<String> items = hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"" + e.getKey() + "\", \"sha256\": \"" + e.getValue() + "\"}")
                .toList();
        return items.stream().collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        X509Certificate x509 = new JcaX509CertificateConverter().setProvider(BC).getCertificate(certificate);

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(
                new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                        .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key), x509));
        generator.addCertificates(new JcaCertStore(List.of(x509)));
        // false: detached, the content is not copied into the signature.
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false).getEncoded(ASN1Encoding.DER);

        // Catches a key that does not belong to the certificate.
        CMSSignedData check = new CMSSignedData(new CMSProcessableByteArray(content), der);
        SignerInformation signer = check.getSignerInfos().getSigners().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(x509))) {
            throw new IllegalStateException("The signature does not verify: do the key and certificate match?");
        }
        return der;
    }
}
