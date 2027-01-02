import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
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
import java.util.stream.Collectors;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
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

/**
 * Build task, run by Maven: lists the libraries embedded in the runnable jar in libraries.json and
 * signs that list.
 *
 * <p>Arguments: jar, private key (encrypted PKCS#8 PEM), certificate (PEM). The key password comes
 * from the SIGNING_PASSWORD environment variable.
 */
public class SignLibraries {

    private static final String LIBRARY_DIRECTORY = "BOOT-INF/lib/";

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path keyFile = Path.of(args[1]);
        Path certificateFile = Path.of(args[2]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // A failed build must not leave the list or signature of an earlier one next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        Security.addProvider(new BouncyCastleProvider());
        byte[] content = describe(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, readKey(keyFile), readCertificate(certificateFile));

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Wrote and signed " + list);
    }

    private static String describe(Path jar) throws IOException, NoSuchAlgorithmException {
        var libraries = new TreeMap<String, String>();
        try (var file = new JarFile(jar.toFile())) {
            for (var entry : file.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARY_DIRECTORY)) {
                    continue;
                }
                try (InputStream in = file.getInputStream(entry)) {
                    var digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    libraries.put(entry.getName().substring(LIBRARY_DIRECTORY.length()),
                            HexFormat.of().formatHex(digest));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No embedded libraries found in " + jar);
        }
        return libraries.entrySet().stream()
                .map(library -> "{\"file\":" + quote(library.getKey()) + ",\"sha256\":\"" + library.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static String quote(String fileName) {
        return '"' + fileName.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private static PrivateKey readKey(Path file) throws Exception {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new IllegalStateException(file + " is not an encrypted PKCS#8 private key");
        }
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                    .build(password.toCharArray());
            return new JcaPEMKeyConverter().getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Cannot decrypt " + file + ": wrong password? Check SIGNING_PASSWORD. " + e.getMessage());
        }
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        if (!(readPem(file) instanceof X509CertificateHolder holder)) {
            throw new IllegalStateException(file + " is not a certificate");
        }
        var certificate = new JcaX509CertificateConverter().getCertificate(holder);
        certificate.checkValidity();
        return certificate;
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.US_ASCII);
                var parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(
                new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                        .build(new JcaContentSignerBuilder("SHA256withRSA").build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        var data = new CMSProcessableByteArray(content);
        byte[] der = generator.generate(data, false).getEncoded("DER");

        // Catches a key and certificate that do not belong together.
        var signer = new CMSSignedData(data, der).getSignerInfos().getSigners().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().build(certificate))) {
            throw new IllegalStateException("The signature does not verify against the certificate");
        }
        return der;
    }
}
