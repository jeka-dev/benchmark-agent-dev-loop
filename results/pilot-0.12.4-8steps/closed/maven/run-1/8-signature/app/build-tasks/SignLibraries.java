import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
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
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.OperatorException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task: lists the libraries embedded in the runnable jar in libraries.json, next to the jar, and signs this
 * file in libraries.json.p7s (detached CMS signature, DER).
 * Run from source by the sign-libraries execution in pom.xml; not part of the application.
 *
 * <p>Arguments: runnable jar, encrypted private key, certificate. The password of the key is the value of the
 * environment variable SIGNING_PASSWORD, or the one of the demo key when it is not set.
 */
public class SignLibraries {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final Provider BOUNCY_CASTLE = new BouncyCastleProvider();

    private record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path keyFile = Path.of(args[1]);
        Path certificateFile = Path.of(args[2]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // If anything fails below, do not leave the files of a previous build next to the new jar
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        List<Library> libraries = librariesIn(jar);
        if (libraries.isEmpty()) {
            fail(jar + " embeds no library: is it the runnable jar?");
        }
        byte[] json = JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
        byte[] signed = sign(json, readKey(keyFile), readCertificate(certificateFile));

        Files.write(list, json);
        Files.write(signature, signed);
    }

    private static List<Library> librariesIn(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            for (JarEntry entry : jarFile.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES) && entry.getName().endsWith(".jar")) {
                    try (InputStream content = jarFile.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.add(new Library(
                                entry.getName().substring(LIBRARIES.length()), HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    private static PrivateKey readKey(Path file) throws IOException {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encryptedKey)) {
            fail(file + " is not an encrypted PKCS#8 private key");
            return null;
        }
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(
                    encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(BOUNCY_CASTLE)
                            .build(password.toCharArray())));
        } catch (IOException | OperatorException | PKCSException | RuntimeException e) {
            fail("Cannot decrypt " + file + ": the password is wrong (environment variable SIGNING_PASSWORD)");
            return null;
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws IOException {
        if (!(readPem(file) instanceof X509CertificateHolder certificate)) {
            fail(file + " is not a certificate");
            return null;
        }
        return certificate;
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BOUNCY_CASTLE).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BOUNCY_CASTLE).build(key), certificate));
        generator.addCertificate(certificate);

        // Detached: the content is not included. The default encoding would be BER, not DER.
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false)
                .getEncoded(ASN1Encoding.DER);
        if (!isValid(signature, content, certificate)) {
            fail("The signature does not match the certificate: is it the one of this private key, and still valid?");
        }
        return signature;
    }

    private static boolean isValid(byte[] signature, byte[] content, X509CertificateHolder certificate)
            throws Exception {
        SignerInformation signer = new CMSSignedData(new CMSProcessableByteArray(content), signature)
                .getSignerInfos().iterator().next();
        try {
            return signer.verify(
                    new JcaSimpleSignerInfoVerifierBuilder().setProvider(BOUNCY_CASTLE).build(certificate));
        } catch (CMSException e) {
            return false;
        }
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
