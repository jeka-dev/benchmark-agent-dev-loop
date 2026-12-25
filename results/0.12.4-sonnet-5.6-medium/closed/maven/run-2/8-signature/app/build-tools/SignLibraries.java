import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.jar.JarFile;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509CertificateHolder;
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
 * Build task, run by Maven once the runnable jar exists: lists the libraries embedded in it in
 * libraries.json and signs that list in libraries.json.p7s. Any failure exits non-zero, which fails
 * the build.
 *
 * <p>Arguments: runnable jar, certificate, encrypted private key. The password of the key comes from
 * the environment variable SIGNING_PASSWORD, so that it never appears on a command line.
 */
public class SignLibraries {

    private record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // A failed build must not leave the list or signature of an earlier jar next to the new one.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        Security.addProvider(new BouncyCastleProvider());
        X509CertificateHolder certificate = read(Path.of(args[1]), X509CertificateHolder.class);
        PrivateKey key = decrypt(Path.of(args[2]));

        List<Library> libraries = librariesOf(jar);
        byte[] content = JsonMapper.shared().writeValueAsBytes(libraries);
        byte[] signed = sign(content, key, new JcaX509CertificateConverter().getCertificate(certificate));

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed the list of " + libraries.size() + " libraries: " + signature);
    }

    private static <T> T read(Path pem, Class<T> type) throws IOException {
        try (var parser = new PEMParser(Files.newBufferedReader(pem))) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IOException(pem + " does not contain a " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }

    private static PrivateKey decrypt(Path pem) throws Exception {
        var encrypted = read(pem, PKCS8EncryptedPrivateKeyInfo.class);
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                    .build(password.toCharArray());
            return new JcaPEMKeyConverter().getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (Exception e) {
            System.err.println("Cannot decrypt " + pem + ": wrong password? Check SIGNING_PASSWORD. ("
                    + e.getMessage() + ")");
            System.exit(1);
            throw e;
        }
    }

    /** The jars that the Spring Boot packaging put inside the runnable jar, sorted by file name. */
    private static List<Library> librariesOf(Path jar) throws IOException, NoSuchAlgorithmException {
        var libraries = new TreeMap<String, Library>();
        try (var zip = new JarFile(jar.toFile())) {
            for (var entry : zip.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith("BOOT-INF/lib/")) {
                    continue;
                }
                String file = entry.getName().substring("BOOT-INF/lib/".length());
                try (var in = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    libraries.put(file, new Library(file, HexFormat.of().formatHex(hash)));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IOException("No embedded library in " + jar + ": is it the runnable jar?");
        }
        return List.copyOf(libraries.values());
    }

    /** A detached CMS signature in DER, which includes the certificate. */
    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        var signer = new JcaContentSignerBuilder("SHA256withRSA").build(key);
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(
                new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                        .build(signer, certificate));
        generator.addCertificate(new JcaX509CertificateHolder(certificate));
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

        // Catches a key that does not belong to the certificate.
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().build(certificate);
        for (SignerInformation info : new CMSSignedData(new CMSProcessableByteArray(content), der)
                .getSignerInfos()) {
            if (!info.verify(verifier)) {
                throw new IOException("The signature does not match the certificate: is the key the right one?");
            }
        }
        return der;
    }
}
