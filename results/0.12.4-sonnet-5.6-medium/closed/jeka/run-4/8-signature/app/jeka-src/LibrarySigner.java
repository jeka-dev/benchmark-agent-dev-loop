import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in the jar, and signs it (detached CMS signature). */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrarySigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";
    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final Provider BC = new BouncyCastleProvider();

    static void sign(Path jar, Path signingDir) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // Removed first, so that a failure leaves no list nor signature of a previous jar
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            List<Map<String, String>> libraries = libraries(jar);
            byte[] content = JsonMapper.builder().build().writeValueAsBytes(libraries);
            byte[] signed = sign(content, signingDir);
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("%s libraries listed and signed.", libraries.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** Read from the jar itself, so that the list can't differ from what is delivered. */
    private static List<Map<String, String>> libraries(Path jar) throws Exception {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARY_DIR)) {
                    continue;
                }
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    hashes.put(entry.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(hash));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        return hashes.entrySet().stream()
                .map(library -> {
                    Map<String, String> result = new java.util.LinkedHashMap<>();
                    result.put("file", library.getKey());
                    result.put("sha256", library.getValue());
                    return result;
                })
                .toList();
    }

    private static byte[] sign(byte[] content, Path signingDir) throws Exception {
        PrivateKey key = readKey(signingDir.resolve("key.pem"));
        X509CertificateHolder certificate = (X509CertificateHolder) readPem(signingDir.resolve("certificate.pem"));

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails if the key is not the one of the certificate, or if the certificate has expired
        boolean valid = new CMSSignedData(new CMSProcessableByteArray(content), signed.getEncoded("DER"))
                .getSignerInfos().getSigners().iterator().next()
                .verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate));
        if (!valid) {
            throw new IllegalStateException("The signature does not match the certificate");
        }
        return signed.getEncoded("DER");
    }

    private static PrivateKey readKey(Path file) throws Exception {
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        PKCS8EncryptedPrivateKeyInfo encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo key;
        try {
            key = encrypted.decryptPrivateKeyInfo(new JcePKCSPBEInputDecryptorProviderBuilder()
                    .setProvider(BC)
                    .build(password.toCharArray()));
        } catch (PKCSException e) {
            throw new IllegalStateException("Cannot decrypt " + file.getFileName()
                    + ": wrong password? It is read from the " + PASSWORD_VARIABLE + " environment variable.", e);
        }
        return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(key);
    }

    private static Object readPem(Path file) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            return parser.readObject();
        }
    }
}
