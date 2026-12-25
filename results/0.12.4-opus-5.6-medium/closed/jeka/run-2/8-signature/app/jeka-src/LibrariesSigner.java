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
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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

/** Writes next to the jar the list of the libraries it embeds, with a detached CMS signature of this list. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesSigner {

    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;

    LibrariesSigner(Path signingDir) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
    }

    void sign(Path jar) {
        JkPathFile listFile = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signatureFile = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // If the task fails, don't leave the files of a previous jar
        listFile.deleteIfExists();
        signatureFile.deleteIfExists();
        try {
            Map<String, String> libraries = checksums(jar);
            byte[] list = toJson(libraries).getBytes(StandardCharsets.UTF_8);
            byte[] signature = sign(list);
            listFile.write(list);
            signatureFile.write(signature);
            JkLog.info("%s libraries listed in %s, signed in %s.", libraries.size(), listFile.get().getFileName(),
                    signatureFile.get().getFileName());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** The SHA-256 of the libraries, by file name in alphabetical order. */
    private static Map<String, String> checksums(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> checksums = new TreeMap<>();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            for (JarEntry entry : (Iterable<JarEntry>) jarFile.stream()::iterator) {
                if (entry.getName().startsWith(LIBRARIES_DIR) && entry.getName().endsWith(".jar")) {
                    try (InputStream content = jarFile.getInputStream(entry)) {
                        byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        checksums.put(entry.getName().substring(LIBRARIES_DIR.length()),
                                HexFormat.of().formatHex(digest));
                    }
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
                .map(entry -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        // false: the content is not included, as the signature is detached
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

        verify(content, signature, certificate);
        return signature;
    }

    /** Fails if the key is not the one of the certificate. */
    private void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException {
        CMSSignedData signedData = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        for (SignerInformation signer : signedData.getSignerInfos()) {
            boolean valid;
            try {
                valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider)
                        .build(certificate));
            } catch (java.security.cert.CertificateException e) {
                throw new GeneralSecurityException(e);
            }
            if (!valid) {
                throw new IllegalStateException(keyFile + " is not the private key of " + certificateFile);
            }
        }
    }

    private PrivateKey readKey() throws IOException, OperatorCreationException {
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (PKCSException | IOException e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile + ": check the password given by the "
                    + PASSWORD_VARIABLE + " environment variable", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(new StringReader(JkPathFile.of(file).readAsString()))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " does not hold a " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
