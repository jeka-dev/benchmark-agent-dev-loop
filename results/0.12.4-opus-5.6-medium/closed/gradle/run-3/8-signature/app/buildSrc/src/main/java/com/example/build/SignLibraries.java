package com.example.build;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.ContentSigner;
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
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Lists the libraries embedded in a Spring Boot jar, with their SHA-256, and signs this list. */
@UntrackedTask(because = "It must always check the password, which Gradle must not record as an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARY_DIRECTORY = "BOOT-INF/lib/";

    // Passed explicitly instead of being registered in the JVM, which outlives the build.
    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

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
    public void sign() throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        Path libraries = getLibraries().get().getAsFile().toPath();
        Path signature = getSignature().get().getAsFile().toPath();
        // If anything fails, do not leave the files of a previous jar next to the new one.
        Files.deleteIfExists(libraries);
        Files.deleteIfExists(signature);

        byte[] list = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build()
                .writeValueAsBytes(listLibraries(getJar().get().getAsFile()));
        byte[] signed = sign(list, readPrivateKey(), readCertificate());

        Files.write(libraries, list);
        Files.write(signature, signed);
    }

    private static List<Library> listLibraries(File jar) throws IOException, GeneralSecurityException {
        Map<String, Library> libraries = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar)) {
            for (Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARY_DIRECTORY)) {
                    continue;
                }
                String file = entry.getName().substring(LIBRARY_DIRECTORY.length());
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    libraries.put(file, new Library(file, HexFormat.of().formatHex(hash)));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        return List.copyOf(libraries.values());
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException, IOException {
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build()).build(signer, certificate));
        generator.addCertificate(certificate);
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);

        checkSignature(signed, certificate);
        return signed.getEncoded("DER");
    }

    /** Fails when the certificate is not the one of the key, or is not valid at the present time. */
    private static void checkSignature(CMSSignedData signed, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException {
        try {
            for (SignerInformation signer : signed.getSignerInfos()) {
                if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate))) {
                    throw new GradleException("The signing certificate does not match the private key");
                }
            }
        } catch (CMSException | CertificateException e) {
            throw new GradleException("The signature cannot be verified with the certificate: " + e.getMessage(), e);
        }
    }

    private PrivateKey readPrivateKey() throws IOException, OperatorCreationException {
        File file = getPrivateKey().get().getAsFile();
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(PROVIDER).build(getPassword().get().toCharArray())));
        } catch (PKCSException | PEMException e) {
            throw new GradleException("Cannot decrypt " + file + ": is SIGNING_PASSWORD right?", e);
        }
    }

    private X509CertificateHolder readCertificate() throws IOException {
        return readPem(getCertificate().get().getAsFile(), X509CertificateHolder.class);
    }

    private static <T> T readPem(File file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath()); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new GradleException(file + " does not hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
