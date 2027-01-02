package com.example.library.build;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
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

/** Lists the libraries embedded in the runnable jar, and signs the list with a detached CMS signature. */
@UntrackedTask(because = "the password must be checked by every build, and not be recorded by Gradle as an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES_DIRECTORY = "BOOT-INF/lib/";

    private final Provider bouncyCastle = new BouncyCastleProvider();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getJar();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getKey();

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
    public void sign() throws IOException, GeneralSecurityException, CMSException, OperatorCreationException {
        Path libraries = path(getLibraries());
        Path signature = path(getSignature());
        // A failure must not leave the files of a previous jar next to the new one
        Files.deleteIfExists(libraries);
        Files.deleteIfExists(signature);

        byte[] list = list(path(getJar()));
        byte[] signed = sign(list, readKey(), readCertificate());
        Files.write(libraries, list);
        Files.write(signature, signed);
    }

    private static byte[] list(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARIES_DIRECTORY)) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        hashes.put(entry.getName().substring(LIBRARIES_DIRECTORY.length()),
                                HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        List<Map<String, String>> libraries = hashes.entrySet().stream().map(library -> {
            Map<String, String> values = new LinkedHashMap<>();
            values.put("file", library.getKey());
            values.put("sha256", library.getValue());
            return values;
        }).toList();
        return JsonMapper.shared().writeValueAsBytes(libraries);
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws CMSException, OperatorCreationException, IOException, GeneralSecurityException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(bouncyCastle).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(bouncyCastle).build(key), certificate));
        generator.addCertificate(certificate);
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);

        for (SignerInformation signer : signed.getSignerInfos()) {
            if (!verifies(signer, certificate)) {
                throw new GradleException("The signature cannot be verified: does "
                        + path(getCertificate()) + " belong to " + path(getKey()) + "?");
            }
        }
        return signed.getEncoded("DER");
    }

    private boolean verifies(SignerInformation signer, X509CertificateHolder certificate)
            throws OperatorCreationException, GeneralSecurityException {
        try {
            return signer.verify(
                    new JcaSimpleSignerInfoVerifierBuilder().setProvider(bouncyCastle).build(certificate));
        } catch (CMSException e) {
            throw new GradleException("The signature cannot be verified: " + e.getMessage(), e);
        }
    }

    private PrivateKey readKey() throws IOException, OperatorCreationException {
        Path file = path(getKey());
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new GradleException(file + " is not an encrypted PKCS#8 private key");
        }
        try {
            return new JcaPEMKeyConverter().setProvider(bouncyCastle).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(bouncyCastle)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | IOException | RuntimeException e) {
            // A wrong password may also go unnoticed by the decryption, and give a key which cannot be parsed
            throw new GradleException("Cannot decrypt " + file + ": is the password in SIGNING_PASSWORD right?", e);
        }
    }

    private X509CertificateHolder readCertificate() throws IOException {
        Path file = path(getCertificate());
        if (!(readPem(file) instanceof X509CertificateHolder certificate)) {
            throw new GradleException(file + " is not an X.509 certificate");
        }
        return certificate;
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static Path path(RegularFileProperty file) {
        return file.get().getAsFile().toPath();
    }
}
