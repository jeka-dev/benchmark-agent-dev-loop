import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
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
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in the runnable jar next to it, with its detached CMS signature. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";
    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";

    // Passed explicitly to each operation, rather than registered in the JVM of the build
    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;

    LibrariesSigner(Path signingDir) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
    }

    void listAndSign(Path jar) {
        JkPathFile listFile = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signatureFile = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // If the signature fails, don't leave the files of a previous jar beside this one
        listFile.deleteIfExists();
        signatureFile.deleteIfExists();
        try {
            Map<String, String> libraries = checksumsByFileName(jar);
            byte[] list = toJson(libraries).getBytes(StandardCharsets.UTF_8);
            byte[] signature = sign(list);
            listFile.write(list);
            signatureFile.write(signature);
            JkLog.info("%s libraries listed and signed in %s", libraries.size(), listFile);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Can't sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private static Map<String, String> checksumsByFileName(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> checksums = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> libraries = zip.stream()
                    .filter(entry -> !entry.isDirectory() && entry.getName().startsWith(LIBRARIES_DIR))
                    .toList();
            for (ZipEntry library : libraries) {
                try (InputStream content = zip.getInputStream(library)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    checksums.put(library.getName().substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        return checksums;
    }

    private static String toJson(Map<String, String> checksums) {
        // Names of Maven artifacts have no character to escape in JSON
        return checksums.entrySet().stream()
                .map(entry -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder()
                .setProvider(provider)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        boolean encapsulated = false;   // detached signature
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), encapsulated)
                .getEncoded(ASN1Encoding.DER);

        verify(content, signature, certificate);
        return signature;
    }

    /** Fails if the certificate is not the one of the key, or was not valid at the time of the signature. */
    private void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException {
        CMSSignedData signedData = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        for (SignerInformation signer : signedData.getSignerInfos()) {
            var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider);
            try {
                if (signer.verify(verifier.build(certificate))) {
                    continue;
                }
            } catch (CMSException e) {
                throw new IllegalStateException(certificateFile + " can't verify the signature: " + e.getMessage(), e);
            }
            throw new IllegalStateException(certificateFile + " is not the certificate of " + keyFile);
        }
    }

    private PrivateKey readKey() throws IOException, OperatorCreationException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        String variable = System.getenv(PASSWORD_VARIABLE);
        char[] password = (variable == null ? DEFAULT_PASSWORD : variable).toCharArray();
        try {
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password)));
        } catch (PKCSException | IOException e) {
            // With a wrong password, the decryption fails or, rarely, gives something that is not a key
            throw new IllegalStateException("Can't decrypt " + keyFile + ": wrong password. Set the environment variable "
                    + PASSWORD_VARIABLE + " to the password of the key.", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't hold the expected PEM object: " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
