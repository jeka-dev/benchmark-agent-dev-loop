import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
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
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build-time tool, run by the sign-libraries step of pom.xml and not part of the application:
 * lists the libraries embedded in the runnable jar in libraries.json, next to the jar, and signs
 * this list in libraries.json.p7s (detached CMS signature, DER).
 *
 * <p>Arguments: runnable jar, encrypted private key (PEM), certificate (PEM).
 * The password of the key is read from SIGNING_PASSWORD.
 */
public class LibrariesSigner {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final BouncyCastleProvider BC = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // Should anything fail, do not leave the files of a previous build next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        PrivateKey key = readKey(Path.of(args[1]));
        X509Certificate certificate = readCertificate(Path.of(args[2]));

        byte[] content = JsonMapper.builder().build()
                .writerWithDefaultPrettyPrinter().writeValueAsBytes(librariesIn(jar));
        byte[] signed = sign(content, key, certificate);
        verify(content, signed, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
    }

    private static List<Library> librariesIn(Path jar) throws Exception {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES) && entry.getName().endsWith(".jar")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        libraries.add(new Library(
                                entry.getName().substring(LIBRARIES.length()), HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            fail(jar + " embeds no library: is it the runnable jar?");
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    private static PrivateKey readKey(Path file) throws IOException {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(BC).build(password.toCharArray())));
        } catch (Exception e) {
            fail("Cannot decrypt " + file + ": is the password in SIGNING_PASSWORD right? (" + e.getMessage() + ")");
            throw new AssertionError(e);
        }
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        return new JcaX509CertificateConverter().setProvider(BC)
                .getCertificate(readPem(file, X509CertificateHolder.class));
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                fail(file + " does not hold the expected PEM object (" + type.getSimpleName() + ")");
            }
            return type.cast(content);
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        boolean encapsulate = false; // detached signature
        return generator.generate(new CMSProcessableByteArray(content), encapsulate).getEncoded("DER");
    }

    /** Catches a certificate which is expired, or is not the one of the key. */
    private static void verify(byte[] content, byte[] signature, X509Certificate certificate) throws Exception {
        CMSSignedData signed = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        for (SignerInformation signer : signed.getSignerInfos()) {
            boolean valid;
            try {
                valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate));
            } catch (CMSException e) {
                fail("The signature cannot be verified with the certificate: " + e.getMessage());
                throw e;
            }
            if (!valid) {
                fail("The certificate is not the one of the private key");
            }
        }
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
