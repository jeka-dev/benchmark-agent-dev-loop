import dev.jeka.core.api.file.JkPathFile;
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
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Lists the libraries embedded in the bootable jar in libraries.json, and signs this file in libraries.json.p7s. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesSigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";
    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";

    private final BouncyCastleProvider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;

    LibrariesSigner(Path signingDir) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
    }

    void listAndSign(Path jar) {
        JkPathFile list = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signature = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // If the build fails, the files of a previous one must not pass for those of this jar
        list.deleteIfExists();
        signature.deleteIfExists();
        try {
            Map<String, String> libraries = checksums(jar);
            byte[] json = toJson(libraries).getBytes(StandardCharsets.UTF_8);
            byte[] signed = sign(json);
            list.write(json);
            signature.write(signed);
            JkLog.info("%s embedded libraries listed and signed.", libraries.size());
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    /** SHA-256 by file name, sorted by file name. */
    private static Map<String, String> checksums(Path jar) throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> entries = zip.stream()
                    .filter(entry -> entry.getName().startsWith(LIBRARY_DIR) && entry.getName().endsWith(".jar"))
                    .toList();
            for (ZipEntry entry : entries) {
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] sha256 = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    result.put(entry.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(sha256));
                }
            }
        }
        if (result.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARY_DIR + " of " + jar);
        }
        return result;
    }

    private static String toJson(Map<String, String> libraries) {
        return libraries.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    /** Returns a detached CMS signature, in DER format. */
    private byte[] sign(byte[] content) throws Exception {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(readKey());
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        SignerInformation signerInfo = signedData.getSignerInfos().iterator().next();
        boolean valid;
        try {
            valid = signerInfo.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate));
        } catch (CMSException e) {
            valid = false;
        }
        if (!valid) {
            throw new IllegalStateException(keyFile + " is not the key of " + certificateFile);
        }
        return signedData.getEncoded("DER");
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        String variable = System.getenv(PASSWORD_VARIABLE);
        String password = variable == null ? DEFAULT_PASSWORD : variable;
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile + ": wrong password? It is the value of "
                    + PASSWORD_VARIABLE + ", or a default one when this variable is not set", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " does not hold the expected PEM object: " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
