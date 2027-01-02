package com.example.build;

import java.io.File;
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
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;
import tools.jackson.databind.json.JsonMapper;

/** Lists the libraries embedded in the runnable jar, and signs this list (detached CMS signature). */
@UntrackedTask(because = "The password must be checked every time, and must not be recorded by Gradle as an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES = "BOOT-INF/lib/";

    /** Passed explicitly rather than registered, which would affect the whole Gradle daemon. */
    private static final Provider BOUNCY_CASTLE = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getJar();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getPrivateKey();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibraries();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    void sign() throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        Path libraries = getLibraries().get().getAsFile().toPath();
        Path signature = getSignature().get().getAsFile().toPath();
        // A failure must not leave the files of a previous jar next to the new one.
        Files.deleteIfExists(libraries);
        Files.deleteIfExists(signature);

        X509Certificate certificate = readCertificate();
        PrivateKey key = readPrivateKey();
        checkMatch(key, certificate);
        byte[] list = list();
        byte[] signed = sign(list, key, certificate);

        Files.write(libraries, list);
        Files.write(signature, signed);
    }

    private byte[] list() throws IOException, GeneralSecurityException {
        Map<String, Library> libraries = new TreeMap<>();
        try (JarFile jar = new JarFile(getJar().get().getAsFile())) {
            for (JarEntry entry : (Iterable<JarEntry>) jar.stream()::iterator) {
                if (entry.getName().startsWith(LIBRARIES) && entry.getName().endsWith(".jar")) {
                    String file = entry.getName().substring(LIBRARIES.length());
                    try (InputStream content = jar.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.put(file, new Library(file, HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new GradleException("No library in " + getJar().get());
        }
        return new JsonMapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries.values());
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException, IOException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BOUNCY_CASTLE).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BOUNCY_CASTLE).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        boolean encapsulate = false; // detached signature
        return generator.generate(new CMSProcessableByteArray(content), encapsulate).getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readPrivateKey() throws IOException, OperatorCreationException {
        File file = getPrivateKey().get().getAsFile();
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new GradleException(file + " is not an encrypted PKCS#8 private key");
        }
        try {
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(BOUNCY_CASTLE)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | IOException | RuntimeException e) {
            throw new GradleException(
                    "Cannot decrypt " + file + ": wrong password? It is read from SIGNING_PASSWORD", e);
        }
    }

    private X509Certificate readCertificate() throws IOException, GeneralSecurityException {
        File file = getCertificate().get().getAsFile();
        if (!(readPem(file) instanceof X509CertificateHolder holder)) {
            throw new GradleException(file + " is not a certificate");
        }
        return new JcaX509CertificateConverter().setProvider(BOUNCY_CASTLE).getCertificate(holder);
    }

    private static Object readPem(File file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.US_ASCII);
                PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private void checkMatch(PrivateKey key, X509Certificate certificate) {
        if (!(key instanceof RSAPrivateKey rsaKey)
                || !(certificate.getPublicKey() instanceof RSAPublicKey publicKey)
                || !rsaKey.getModulus().equals(publicKey.getModulus())) {
            throw new GradleException(getPrivateKey().get() + " is not the RSA key of " + getCertificate().get());
        }
    }
}
