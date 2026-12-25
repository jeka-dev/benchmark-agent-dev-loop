import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Build tool, not part of the application: lists the libraries embedded in the runnable jar in
 * libraries.json, and signs this list in libraries.json.p7s, both next to the jar. Run by Maven (see
 * maven-antrun-plugin in pom.xml).
 *
 * <p>Arguments: runnable jar, private key, certificate. The password of the key is read from the
 * environment variable SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final BouncyCastleProvider BOUNCY_CASTLE = new BouncyCastleProvider();

    private record Library(String file, String sha256) {
    }

    private static class BuildFailure extends Exception {
        BuildFailure(String message) {
            super(message);
        }
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // If the build fails, the files of a previous build must not be taken for those of this jar
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);
        try {
            byte[] content = JsonMapper.builder().build().writerWithDefaultPrettyPrinter()
                    .writeValueAsBytes(librariesOf(jar));
            byte[] signed = sign(content, readKey(Path.of(args[1])), readCertificate(Path.of(args[2])));
            Files.write(list, content);
            Files.write(signature, signed);
        } catch (BuildFailure ex) {
            System.err.println(ex.getMessage());
            System.exit(1);
        }
    }

    private static List<Library> librariesOf(Path jar) throws Exception {
        Map<String, Library> libraries = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES) && !entry.isDirectory()) {
                    String file = entry.getName().substring(LIBRARIES.length());
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.put(file, new Library(file, HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new BuildFailure(jar + " embeds no library: it is not the runnable jar");
        }
        return List.copyOf(libraries.values());
    }

    private static PrivateKey readKey(Path file) throws Exception {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new BuildFailure(file + " is not an encrypted PKCS#8 private key");
        }
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(BOUNCY_CASTLE)
                            .build(password.toCharArray())));
        } catch (PKCSException | IOException ex) {
            throw new BuildFailure("Cannot decrypt " + file + ": wrong password? It is taken from the environment"
                    + " variable SIGNING_PASSWORD, or is the default one when it is not set (" + ex.getMessage() + ")");
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws Exception {
        if (!(readPem(file) instanceof X509CertificateHolder certificate)) {
            throw new BuildFailure(file + " is not a certificate");
        }
        return certificate;
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    /** Returns a detached CMS signature in DER format, once checked against the certificate. */
    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BOUNCY_CASTLE).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BOUNCY_CASTLE).build(key), certificate));
        generator.addCertificate(certificate);
        CMSProcessableByteArray data = new CMSProcessableByteArray(content);
        byte[] signature = generator.generate(data, false).getEncoded("DER");

        boolean valid;
        try {
            valid = new CMSSignedData(data, signature).getSignerInfos().iterator().next().verify(
                    new JcaSimpleSignerInfoVerifierBuilder().setProvider(BOUNCY_CASTLE).build(certificate));
        } catch (CMSException ex) {
            throw new BuildFailure("The signature does not match the certificate: " + ex.getMessage());
        }
        if (!valid) {
            throw new BuildFailure("The signature does not match the certificate: is it the one of the private key?");
        }
        return signature;
    }
}
