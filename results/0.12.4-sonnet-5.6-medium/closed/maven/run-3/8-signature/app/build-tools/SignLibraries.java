import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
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
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

/**
 * Build task: lists the libraries embedded in the runnable jar and signs that list.
 * Run by Maven (see pom.xml); it is not part of the application.
 *
 * <p>Arguments: jar, encrypted PKCS#8 key, certificate. The password of the key is taken from the
 * environment variable SIGNING_PASSWORD.
 */
public class SignLibraries {

    private static final Provider BC = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // A failed build must not leave the list or signature of an earlier one behind.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        String password = System.getenv("SIGNING_PASSWORD");
        PrivateKey key = readKey(Path.of(args[1]), password != null ? password : "library-demo");
        X509CertificateHolder certificate = readPem(Path.of(args[2]), X509CertificateHolder.class);

        byte[] content = toJson(hashLibraries(jar)).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, key, certificate);
        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static PrivateKey readKey(Path file, String password) throws Exception {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        PrivateKeyInfo key;
        try {
            key = encrypted.decryptPrivateKeyInfo(new JcePKCSPBEInputDecryptorProviderBuilder()
                    .setProvider(BC)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            System.err.println("Cannot decrypt " + file + ": wrong password? Set SIGNING_PASSWORD. ("
                    + e.getMessage() + ")");
            System.exit(1);
            return null;
        }
        return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(key);
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IOException(file + " does not hold a " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }

    /** SHA-256 of each library in the jar, by file name, in order. */
    private static Map<String, String> hashLibraries(Path jar) throws IOException, NoSuchAlgorithmException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> libraries = zip.stream()
                    .filter(entry -> !entry.isDirectory() && entry.getName().startsWith("BOOT-INF/lib/"))
                    .toList();
            for (ZipEntry library : libraries) {
                try (InputStream content = zip.getInputStream(library)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    hashes.put(library.getName().substring("BOOT-INF/lib/".length()),
                            HexFormat.of().formatHex(hash));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IOException("No library in " + jar + ": is it the runnable jar?");
        }
        return hashes;
    }

    private static String toJson(Map<String, String> hashes) {
        return hashes.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(
                        library.getKey().replace("\\", "\\\\").replace("\"", "\\\""), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    /** A detached CMS signature in DER, including the certificate. */
    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails the build if, for one, the key does not belong to the certificate.
        SignerInformation signer = new CMSSignedData(new CMSProcessableByteArray(content), signed.getEncoded())
                .getSignerInfos().getSigners().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate))) {
            throw new IllegalStateException("The signature does not verify with the certificate");
        }
        return signed.getEncoded("DER");
    }
}
