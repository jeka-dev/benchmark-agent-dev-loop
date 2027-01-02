import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes, next to the runnable jar, the signed list of the libraries it embeds. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")   // for the build only: not in the jar of the application
class LibraryListSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private static final String DEFAULT_PASSWORD = "library-demo";

    static void sign(Path jar, Path signingDir) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // First, so that a failure doesn't leave the files of a previous jar next to the new one
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            Map<String, String> hashes = hashLibraries(jar);
            byte[] content = toJson(hashes).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            byte[] signed = signDetached(content, signingDir.resolve("key.pem"),
                    signingDir.resolve("certificate.pem"));
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("%s libraries listed and signed.", hashes.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException | CertificateException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Can't sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** SHA-256 of each library, as stored in the jar, by file name in alphabetical order. */
    private static Map<String, String> hashLibraries(Path jar) throws IOException, NoSuchAlgorithmException {
        Map<String, String> result = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String path = entry.getName();
                if (entry.isDirectory() || !path.startsWith(LIBRARIES_DIR) || !path.endsWith(".jar")) {
                    continue;
                }
                try (InputStream library = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                    result.put(path.substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(hash));
                }
            }
        }
        if (result.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        return result;
    }

    private static String toJson(Map<String, String> hashes) {
        return hashes.entrySet().stream()
                .map(entry -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(
                        entry.getKey().replace("\\", "\\\\").replace("\"", "\\\""), entry.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static byte[] signDetached(byte[] content, Path keyFile, Path certificateFile)
            throws IOException, CertificateException, OperatorCreationException, CMSException {
        var provider = new BouncyCastleProvider();
        PrivateKey key = readKey(keyFile, provider);
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);

        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        var data = new CMSProcessableByteArray(content);
        byte[] signature = generator.generate(data, false).getEncoded("DER");   // false: detached

        // Detects a key which is not the one of the certificate
        SignerInformation signer = new CMSSignedData(data, signature).getSignerInfos().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
            throw new IllegalStateException(keyFile + " is not the key of " + certificateFile);
        }
        return signature;
    }

    private static PrivateKey readKey(Path keyFile, BouncyCastleProvider provider)
            throws IOException, OperatorCreationException {
        var encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            PrivateKeyInfo keyInfo = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(keyInfo);
        } catch (PKCSException e) {
            throw new IllegalStateException(
                    "Can't decrypt " + keyFile + ": wrong password? It is read from SIGNING_PASSWORD.", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't contain a " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
