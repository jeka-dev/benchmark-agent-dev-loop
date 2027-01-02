import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

/** Writes the list of the libraries embedded in a Spring Boot jar, and its detached signature, next to this jar. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87") // of the build only: not in the jar of the application
class LibrarySigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    // Passed explicitly where needed, rather than registered for the whole JVM of the build
    private final Provider provider = new BouncyCastleProvider();

    private final Path keyFile;
    private final Path certificateFile;
    private final char[] password;

    LibrarySigner(Path keyFile, Path certificateFile, String password) {
        this.keyFile = keyFile;
        this.certificateFile = certificateFile;
        this.password = password.toCharArray();
    }

    void sign(Path jar) {
        Path listFile = jar.resolveSibling("libraries.json");
        Path signatureFile = jar.resolveSibling("libraries.json.p7s");
        try {
            // A failure must not leave the files of a previous build next to the new jar
            Files.deleteIfExists(listFile);
            Files.deleteIfExists(signatureFile);

            Map<String, String> checksums = libraryChecksums(jar);
            byte[] list = toJson(checksums).getBytes(StandardCharsets.UTF_8);
            byte[] signature = signature(list);
            Files.write(listFile, list);
            Files.write(signatureFile, signature);
            JkLog.info("%s libraries listed in %s, signed.", checksums.size(), listFile.getFileName());
        } catch (IOException | GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    /** Returns the SHA-256 of the libraries by file name, sorted. */
    private static Map<String, String> libraryChecksums(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> checksums = new TreeMap<>();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            List<JarEntry> libraries = jarFile.stream()
                    .filter(entry -> entry.getName().startsWith(LIBRARY_DIR) && entry.getName().endsWith(".jar"))
                    .toList();
            for (JarEntry library : libraries) {
                try (InputStream content = jarFile.getInputStream(library)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    checksums.put(library.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARY_DIR + " of " + jar);
        }
        return checksums;
    }

    /** The names of jar files and the checksums hold no character to escape. */
    private static String toJson(Map<String, String> checksums) {
        return checksums.entrySet().stream()
                .map(entry -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    /** Returns a detached CMS signature, in DER format, including the certificate. */
    private byte[] signature(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(readKey());

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()).build(signer, certificate));
        generator.addCertificate(certificate);
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails if the certificate is expired, or is not the one of the key
        for (SignerInformation information : signedData.getSignerInfos()) {
            if (!information.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
                throw new IllegalStateException(certificateFile + " is not the certificate of " + keyFile);
            }
        }
        return signedData.getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(
                    new JcePKCSPBEInputDecryptorProviderBuilder().setProvider(provider).build(password));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (PKCSException | IOException | RuntimeException e) {
            // Depending on the wrong password, either the decryption fails or it gives meaningless bytes
            throw new IllegalStateException("Cannot decrypt " + keyFile + ": wrong password in SIGNING_PASSWORD?", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " does not hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
