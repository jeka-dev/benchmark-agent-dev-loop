import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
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
 * Build step: lists the libraries embedded in the runnable jar in libraries.json, next to the jar, and signs that
 * list into libraries.json.p7s (detached CMS, DER, SHA-256 with RSA, certificate included).
 *
 * <p>The key password is read from SIGNING_PASSWORD, so that it never appears on a command line.
 *
 * <p>Usage: java SignLibraries.java &lt;jar&gt; &lt;encrypted PKCS#8 key&gt; &lt;certificate&gt;
 */
public class SignLibraries {

    private static final String LIBRARY_DIRECTORY = "BOOT-INF/lib/";

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]).toAbsolutePath();
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // A failed build must not leave the files of an earlier one beside the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        byte[] content = describe(libraries(jar)).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, Path.of(args[1]), Path.of(args[2]));

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    /** SHA-256 of each embedded library, read from the jar itself and sorted by file name. */
    private static Map<String, String> libraries(Path jar) throws IOException, NoSuchAlgorithmException {
        Map<String, String> libraries = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> entries = zip.stream()
                    .filter(entry -> !entry.isDirectory())
                    .filter(entry -> entry.getName().startsWith(LIBRARY_DIRECTORY))
                    .toList();
            for (ZipEntry entry : entries) {
                try (InputStream in = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    libraries.put(entry.getName().substring(LIBRARY_DIRECTORY.length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw fail("No libraries found in " + jar + ": has it been repackaged?");
        }
        return libraries;
    }

    private static String describe(Map<String, String> libraries) {
        return libraries.entrySet().stream()
                .map(library -> {
                    // Such names do not occur in Maven artifacts; refusing them avoids having to escape JSON.
                    if (!library.getKey().matches("[A-Za-z0-9._+-]+")) {
                        throw fail("Unexpected library file name: " + library.getKey());
                    }
                    return "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(library.getKey(), library.getValue());
                })
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static byte[] sign(byte[] content, Path keyFile, Path certificateFile) throws Exception {
        var provider = new BouncyCastleProvider();
        X509CertificateHolder certificate = (X509CertificateHolder) readPem(certificateFile);
        PrivateKey key = decrypt(keyFile, provider);

        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                        new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        var message = new CMSProcessableByteArray(content);
        byte[] der = generator.generate(message, false).getEncoded("DER");

        // Catches a key and certificate that do not belong together.
        SignerInformation signer = new CMSSignedData(message, der).getSignerInfos().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
            throw fail("The signature does not verify with " + certificateFile);
        }
        return der;
    }

    private static PrivateKey decrypt(Path keyFile, BouncyCastleProvider provider) throws IOException {
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(keyFile);
        String password = Objects.requireNonNullElse(System.getenv("SIGNING_PASSWORD"), "library-demo");
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(password.toCharArray());
            return new JcaPEMKeyConverter()
                    .setProvider(provider)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (Exception e) {
            throw fail("Cannot decrypt " + keyFile + ": wrong password? Check SIGNING_PASSWORD.");
        }
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    /** Reports the problem without a stack trace. */
    private static AssertionError fail(String message) {
        System.err.println(message);
        System.exit(1);
        return new AssertionError();
    }
}
