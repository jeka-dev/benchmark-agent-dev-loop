import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.cert.CertificateException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven (see pom.xml) once the runnable jar is created: lists the libraries embedded in the jar
 * in {@code libraries.json}, next to it, and signs this list in {@code libraries.json.p7s} (detached CMS, DER).
 * Anything wrong is explained on the standard error, with a non-zero exit code.
 *
 * <p>Arguments: runnable jar, encrypted private key, certificate. The password of the key is read from the
 * {@code SIGNING_PASSWORD} environment variable.
 */
public class SignLibraries {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final Provider BOUNCY_CASTLE = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // If the task fails, do not leave files that describe a previous jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        PrivateKey key = readKey(Path.of(args[1]));
        X509CertificateHolder certificate = readPem(Path.of(args[2]), X509CertificateHolder.class);

        byte[] content = new JsonMapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries(jar));
        byte[] signed = sign(content, key, certificate);
        Files.write(list, content);
        Files.write(signature, signed);
    }

    private static List<Library> libraries(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (JarFile file = new JarFile(jar.toFile())) {
            for (JarEntry entry : file.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES) && entry.getName().endsWith(".jar")) {
                    try (InputStream in = file.getInputStream(entry)) {
                        libraries.add(new Library(entry.getName().substring(LIBRARIES.length()), sha256(in)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            fail("No library found in " + jar + ": is it the runnable jar?");
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    private static String sha256(InputStream in) throws IOException, GeneralSecurityException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        new DigestInputStream(in, digest).transferTo(OutputStream.nullOutputStream());
        return HexFormat.of().formatHex(digest.digest());
    }

    private static PrivateKey readKey(Path file) throws IOException, OperatorCreationException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(BOUNCY_CASTLE)
                            .build(password.toCharArray())));
        } catch (PKCSException | IOException | RuntimeException e) {
            // A wrong password either breaks the decryption or, rarely, gives bytes that are not a key.
            fail("Cannot decrypt " + file + ": wrong password? Check the SIGNING_PASSWORD environment variable ("
                    + e.getMessage() + ")");
            throw new AssertionError(e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                fail(file + " does not contain the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws CMSException, IOException, OperatorCreationException, GeneralSecurityException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder()
                .setProvider(BOUNCY_CASTLE)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificate(certificate);
        CMSProcessableByteArray data = new CMSProcessableByteArray(content);
        // Without the encapsulated content: the signature is detached. The default encoding would be BER, not DER.
        byte[] signature = generator.generate(data, false).toASN1Structure().getEncoded(ASN1Encoding.DER);

        verify(new CMSSignedData(data, signature), certificate);
        return signature;
    }

    /** Detects a certificate that is not the one of the key, or that is not valid today. */
    private static void verify(CMSSignedData signedData, X509CertificateHolder certificate)
            throws OperatorCreationException, GeneralSecurityException {
        String reason = "";
        try {
            SignerInformation signer = signedData.getSignerInfos().iterator().next();
            if (signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BOUNCY_CASTLE).build(certificate))) {
                return;
            }
        } catch (CMSException | CertificateException e) {
            reason = " (" + e.getMessage() + ")";
        }
        fail("The certificate does not verify the signature: it must match the private key and be valid today"
                + reason);
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
