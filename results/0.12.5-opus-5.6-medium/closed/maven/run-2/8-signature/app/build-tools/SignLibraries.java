import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven (see pom.xml): lists the libraries embedded in the runnable jar in libraries.json, next
 * to the jar, and signs this list in libraries.json.p7s. It is not part of the application.
 *
 * <p>Arguments: runnable jar, private key, certificate. The password of the key is in SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final String LIBRARIES_DIRECTORY = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";

    private static final BouncyCastleProvider BOUNCY_CASTLE = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path keyFile = Path.of(args[1]);
        Path certificateFile = Path.of(args[2]);
        Path listFile = jar.resolveSibling("libraries.json");
        Path signatureFile = jar.resolveSibling("libraries.json.p7s");
        // If this build fails, do not leave the files of a previous one next to the new jar
        Files.deleteIfExists(listFile);
        Files.deleteIfExists(signatureFile);
        try {
            byte[] list = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build()
                    .writeValueAsString(librariesOf(jar))
                    .getBytes(StandardCharsets.UTF_8);
            byte[] signature = sign(list, readPrivateKey(keyFile), readCertificate(certificateFile));
            Files.write(listFile, list);
            Files.write(signatureFile, signature);
        } catch (SigningException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static List<Library> librariesOf(Path jar) throws Exception {
        Map<String, Library> libraries = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                if (entry.getName().startsWith(LIBRARIES_DIRECTORY) && entry.getName().endsWith(".jar")) {
                    String file = entry.getName().substring(LIBRARIES_DIRECTORY.length());
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.put(file, new Library(file, HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new SigningException(jar + " embeds no library: is it really the runnable jar?");
        }
        return List.copyOf(libraries.values());
    }

    private static PrivateKey readPrivateKey(Path file) throws Exception {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encryptedKey)) {
            throw new SigningException(file + " is not an encrypted PKCS#8 private key");
        }
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            PrivateKeyInfo key = encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(BOUNCY_CASTLE)
                    .build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(key);
        } catch (PKCSException | IOException | IllegalArgumentException e) {
            throw new SigningException("Cannot decrypt " + file + ": the password is wrong (environment variable"
                    + " SIGNING_PASSWORD)");
        }
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        if (!(readPem(file) instanceof X509CertificateHolder certificate)) {
            throw new SigningException(file + " is not a certificate");
        }
        return new JcaX509CertificateConverter().setProvider(BOUNCY_CASTLE).getCertificate(certificate);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = new FileReader(file.toFile(), StandardCharsets.US_ASCII);
                PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    /** Returns a detached CMS signature, DER encoded, which includes the certificate. */
    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(BOUNCY_CASTLE).build(key);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BOUNCY_CASTLE).build())
                .build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails when the key and the certificate do not belong together, or the certificate is not valid today
        SignerInformation signature = signedData.getSignerInfos().iterator().next();
        try {
            if (!signature.verify(new JcaSimpleSignerInfoVerifierBuilder()
                    .setProvider(BOUNCY_CASTLE)
                    .build(certificate))) {
                throw new SigningException("The private key does not match the certificate");
            }
        } catch (CMSException e) {
            throw new SigningException("The signature cannot be verified with the certificate: " + e.getMessage());
        }
        return signedData.getEncoded(ASN1Encoding.DER);
    }

    private static class SigningException extends RuntimeException {

        SigningException(String message) {
            super(message);
        }
    }
}
