import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSException;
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
 * Build step, run by Maven straight from this source file (see pom.xml): lists the libraries
 * embedded in the runnable jar in libraries.json, next to the jar, and signs this list in
 * libraries.json.p7s (detached CMS signature, DER).
 *
 * <p>Arguments: runnable jar, encrypted private key, certificate. The password of the key is read
 * from the environment variable SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final BouncyCastleProvider BC = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // If this fails, leave no files from a previous build that do not match the new jar
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        byte[] json = toJson(hashLibraries(jar)).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(json, readKey(Path.of(args[1])), readCertificate(Path.of(args[2])));

        Files.write(list, json);
        Files.write(signature, signed);
    }

    /** SHA-256 of each embedded library, sorted by file name. */
    private static Map<String, String> hashLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            for (JarEntry entry : jarFile.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES) && !entry.isDirectory()) {
                    try (InputStream content = jarFile.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        hashes.put(entry.getName().substring(LIBRARIES.length()), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            fail("No library in " + jar + ": this step must run after the runnable jar is created");
        }
        return hashes;
    }

    private static String toJson(Map<String, String> hashes) {
        return hashes.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(
                        library.getKey().replace("\\", "\\\\").replace("\"", "\\\""), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static PrivateKey readKey(Path file) throws IOException, OperatorCreationException {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            fail(file + " is not an encrypted PKCS#8 private key");
            return null;
        }
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(BC).build(password.toCharArray());
        try {
            return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (PKCSException | IOException | RuntimeException e) {
            // A wrong password can also go unnoticed by the decryption, and give an unreadable key
            fail("Cannot decrypt " + file + ": the password (environment variable SIGNING_PASSWORD) is wrong");
            return null;
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws IOException {
        if (readPem(file) instanceof X509CertificateHolder certificate) {
            return certificate;
        }
        fail(file + " is not an X.509 certificate");
        return null;
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                        new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        boolean encapsulate = false;
        CMSSignedData signature = generator.generate(new CMSProcessableByteArray(content), encapsulate);
        checkSignature(signature, certificate);
        return signature.getEncoded(ASN1Encoding.DER);
    }

    /** Catches a certificate which is not the one of the key, or not valid today. */
    private static void checkSignature(CMSSignedData signature, X509CertificateHolder certificate)
            throws Exception {
        SignerInformation signer = signature.getSignerInfos().iterator().next();
        String reason = "it is not the certificate of the private key";
        boolean valid = false;
        try {
            valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate));
        } catch (CMSException e) {
            reason = e.getMessage();
        }
        if (!valid) {
            fail("The signature cannot be verified with the certificate: " + reason);
        }
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
