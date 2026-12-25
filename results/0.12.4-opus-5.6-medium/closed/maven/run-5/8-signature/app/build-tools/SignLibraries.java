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
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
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
import org.bouncycastle.operator.OperatorException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/**
 * Build-time tool, run from source by the Maven build: lists the libraries embedded in the runnable jar in
 * libraries.json, next to the jar, and signs this list in libraries.json.p7s (detached CMS signature, DER).
 * Arguments: jar, private key, certificate. The key password comes from SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path keyFile = Path.of(args[1]);
        Path certificateFile = Path.of(args[2]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // Never leave the files of a previous build next to a new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);
        try {
            byte[] content = toJson(hashLibraries(jar));
            byte[] signed = sign(content, readKey(keyFile), readCertificate(certificateFile));
            Files.write(list, content);
            Files.write(signature, signed);
        } catch (SigningException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    /** Returns the SHA-256 of each embedded library, sorted by file name. */
    private static Map<String, String> hashLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            for (JarEntry entry : (Iterable<JarEntry>) jarFile.stream()::iterator) {
                if (entry.getName().startsWith(LIBRARIES) && entry.getName().endsWith(".jar")) {
                    hashes.put(entry.getName().substring(LIBRARIES.length()), sha256(jarFile, entry));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new SigningException(jar + " embeds no library: is it the runnable jar?");
        }
        return hashes;
    }

    private static String sha256(JarFile jarFile, JarEntry entry) throws IOException, GeneralSecurityException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new DigestInputStream(jarFile.getInputStream(entry), digest)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static byte[] toJson(Map<String, String> hashes) {
        JsonMapper json = new JsonMapper();
        ArrayNode libraries = json.createArrayNode();
        hashes.forEach((file, sha256) -> libraries.addObject().put("file", file).put("sha256", sha256));
        return json.writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
    }

    private static PrivateKey readKey(Path file) throws IOException, OperatorException {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new SigningException(file + " is not an encrypted PKCS#8 private key");
        }
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(PROVIDER)
                    .build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(key);
        } catch (PKCSException | IOException | RuntimeException e) {
            throw new SigningException("Cannot decrypt " + file + ": wrong password? Check SIGNING_PASSWORD");
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws IOException {
        if (readPem(file) instanceof X509CertificateHolder certificate) {
            return certificate;
        }
        throw new SigningException(file + " is not a certificate");
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                        new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);
        if (!isValid(signed, certificate)) {
            throw new SigningException("The private key does not match the certificate");
        }
        return signed.getEncoded(ASN1Encoding.DER);
    }

    private static boolean isValid(CMSSignedData signed, X509CertificateHolder certificate) throws Exception {
        SignerInformation signer = signed.getSignerInfos().iterator().next();
        try {
            return signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate));
        } catch (CMSException e) {
            return false;
        }
    }

    private static class SigningException extends RuntimeException {

        SigningException(String message) {
            super(message);
        }
    }
}
