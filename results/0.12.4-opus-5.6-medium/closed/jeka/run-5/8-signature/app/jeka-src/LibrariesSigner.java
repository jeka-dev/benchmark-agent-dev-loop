import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.ASN1Encoding;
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
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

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
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;

/** Writes the list of the libraries embedded in a Spring Boot jar, and its detached CMS signature, next to the jar. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;
    private final String password;

    LibrariesSigner(Path keyFile, Path certificateFile, String password) {
        this.keyFile = keyFile;
        this.certificateFile = certificateFile;
        this.password = password;
    }

    void writeSignedList(Path jar) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // A failure must not leave the files of a previous jar next to this one
        JkPathFile.of(list).deleteIfExists();
        JkPathFile.of(signature).deleteIfExists();
        try {
            byte[] content = toJson(hashLibraries(jar)).getBytes(StandardCharsets.UTF_8);
            byte[] signed = sign(content);
            Files.write(list, content);
            Files.write(signature, signed);
        } catch (IOException | GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Can't sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    /** Returns the SHA-256 of the libraries by file name, sorted. */
    private static Map<String, String> hashLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            for (ZipEntry entry : jarFile.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES_DIR) && entry.getName().endsWith(".jar")) {
                    try (InputStream library = jarFile.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                        hashes.put(entry.getName().substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        return hashes;
    }

    private static String toJson(Map<String, String> hashes) {
        // The names of jar files have no character to escape in JSON
        return hashes.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(readKey());
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()).build(signer, certificate));
        generator.addCertificate(certificate);
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        // Detects a key that is not the one of the certificate
        SignerInformation signerInfo = signedData.getSignerInfos().iterator().next();
        if (!signerInfo.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
            throw new IllegalStateException(keyFile + " is not the key of " + certificateFile);
        }
        return signedData.getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(encryptedKey.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray())));
        } catch (PKCSException | OperatorCreationException | IOException e) {
            throw new IllegalStateException("Can't decrypt " + keyFile + ": is SIGNING_PASSWORD right?", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
