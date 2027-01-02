import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import java.security.Provider;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Lists the libraries embedded in a Spring Boot jar, and signs this list. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")   // library of the build only
class LibrariesSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;
    private final char[] password;

    LibrariesSigner(Path keyFile, Path certificateFile, String password) {
        this.keyFile = keyFile;
        this.certificateFile = certificateFile;
        this.password = password.toCharArray();
    }

    /** Creates libraries.json and its detached signature libraries.json.p7s next to the jar. */
    void run(Path jar) {
        Path listFile = jar.resolveSibling("libraries.json");
        Path signatureFile = jar.resolveSibling("libraries.json.p7s");
        // Nothing left from the previous build if this one fails
        JkPathFile.of(listFile).deleteIfExists();
        JkPathFile.of(signatureFile).deleteIfExists();
        try {
            Map<String, String> libraries = checksums(jar);
            byte[] list = toJson(libraries).getBytes(StandardCharsets.UTF_8);
            byte[] signature = sign(list);
            Files.write(listFile, list);
            Files.write(signatureFile, signature);
            JkLog.info("%s libraries listed and signed in %s.", libraries.size(), listFile.getFileName());
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    /** SHA-256 by file name, sorted by name. */
    private static Map<String, String> checksums(Path jar) throws Exception {
        Map<String, String> checksums = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARIES_DIR)
                        || !entry.getName().endsWith(".jar")) {
                    continue;
                }
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    checksums.put(entry.getName().substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        return checksums;
    }

    private static String toJson(Map<String, String> checksums) {
        return checksums.entrySet().stream()
                .map(e -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(e.getKey(), e.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private byte[] sign(byte[] content) throws Exception {
        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);
        verify(signedData, certificate);
        return signedData.getEncoded(ASN1Encoding.DER);
    }

    /** Fails when the certificate is not the one of the key. */
    private void verify(CMSSignedData signedData, X509CertificateHolder certificate) throws Exception {
        boolean valid;
        try {
            SignerInformation signer = signedData.getSignerInfos().getSigners().iterator().next();
            valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate));
        } catch (CMSException e) {
            valid = false;
        }
        if (!valid) {
            throw new IllegalStateException(certificateFile + " is not a valid certificate for the key " + keyFile);
        }
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (Exception e) {
            // According to the bytes it gives, a wrong password fails at the decryption or at the parsing of the key
            throw new IllegalStateException("Cannot decrypt " + keyFile
                    + ": wrong password? It is read from the environment variable SIGNING_PASSWORD", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IllegalStateException(file + " does not contain a PEM object of type " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }
}
