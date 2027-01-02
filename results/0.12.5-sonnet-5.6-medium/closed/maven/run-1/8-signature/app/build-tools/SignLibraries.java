import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Security;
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

/**
 * Build task, run by Maven (see pom.xml) once the runnable jar exists: writes libraries.json, the list of
 * the libraries embedded in the jar, and libraries.json.p7s, its detached CMS signature.
 *
 * Arguments: jar, private key, certificate. The password of the key is read from SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final String PROVIDER = BouncyCastleProvider.PROVIDER_NAME;

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // A list or signature left by an earlier build must not be delivered with this jar
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        Security.addProvider(new BouncyCastleProvider());
        PrivateKey key = readKey(Path.of(args[1]));
        X509Certificate certificate = readCertificate(Path.of(args[2]));

        byte[] content = describeLibraries(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, key, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static String describeLibraries(Path jar) throws Exception {
        var hashes = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar.toFile())) {
            for (var entry : zip.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith("BOOT-INF/lib/")) {
                    continue;
                }
                String file = entry.getName().substring("BOOT-INF/lib/".length());
                // Also guarantees that the name needs no escaping in JSON
                if (!file.matches("[A-Za-z0-9._+-]+")) {
                    throw new IOException("Unexpected library name: " + entry.getName());
                }
                try (var in = zip.getInputStream(entry)) {
                    var digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    hashes.put(file, HexFormat.of().formatHex(digest));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IOException("No library found in " + jar + ": is it the runnable jar?");
        }
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"" + e.getKey() + "\", \"sha256\": \"" + e.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static PrivateKey readKey(Path file) throws Exception {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo info;
        try {
            info = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(PROVIDER)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            System.err.println("Cannot decrypt " + file + ": wrong password? Check SIGNING_PASSWORD.");
            System.exit(1);
            return null;
        }
        return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(info);
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        return new JcaX509CertificateConverter()
                .setProvider(PROVIDER)
                .getCertificate((X509CertificateHolder) readPem(file));
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file);
                var parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

        // Catches a key that does not belong to the certificate
        var parsed = new CMSSignedData(new CMSProcessableByteArray(content), der);
        SignerInformation signer = parsed.getSignerInfos().getSigners().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate))) {
            throw new IllegalStateException("The signature does not verify with the certificate");
        }
        return der;
    }
}
