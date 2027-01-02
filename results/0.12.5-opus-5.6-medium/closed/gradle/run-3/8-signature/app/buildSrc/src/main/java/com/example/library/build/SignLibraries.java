package com.example.library.build;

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
import java.util.Collections;
import java.util.HexFormat;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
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
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Lists the libraries embedded in the runnable jar, and signs this list. */
@UntrackedTask(because = "the password must be checked by every build, and Gradle would store it if it were an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES_PATH = "BOOT-INF/lib/";

    private final Provider bouncyCastle = new BouncyCastleProvider();

    @InputFile
    public abstract RegularFileProperty getJar();

    @InputFile
    public abstract RegularFileProperty getKey();

    @InputFile
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibraries();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    void sign() throws IOException, GeneralSecurityException {
        Path libraries = getLibraries().get().getAsFile().toPath();
        Path signature = getSignature().get().getAsFile().toPath();
        // A failure must not leave the files of a former jar next to this one.
        Files.deleteIfExists(libraries);
        Files.deleteIfExists(signature);

        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(getCertificate(), X509CertificateHolder.class);
        byte[] list = list(getJar().get().getAsFile());
        byte[] signed = sign(list, key, certificate);

        Files.write(libraries, list);
        Files.write(signature, signed);
    }

    private static byte[] list(File jar) throws IOException, GeneralSecurityException {
        SortedMap<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar)) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                if (entry.getName().startsWith(LIBRARIES_PATH) && !entry.isDirectory()) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        hashes.put(entry.getName().substring(LIBRARIES_PATH.length()), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        JsonMapper json = JsonMapper.shared();
        ArrayNode array = json.createArrayNode();
        hashes.forEach((file, sha256) -> array.addObject().put("file", file).put("sha256", sha256));
        return json.writerWithDefaultPrettyPrinter().writeValueAsString(array).getBytes(StandardCharsets.UTF_8);
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(bouncyCastle)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(bouncyCastle)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | OperatorCreationException | IOException | RuntimeException e) {
            throw new GradleException("Cannot decrypt " + getKey().get() + ": is SIGNING_PASSWORD right?", e);
        }
    }

    private static <T> T readPem(RegularFileProperty file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.get().getAsFile().toPath());
                PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new GradleException(file.get() + " does not hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }

    /** Returns a detached CMS signature, once checked against the certificate. */
    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws IOException {
        try {
            CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder()
                    .setProvider(bouncyCastle)
                    .build("SHA256withRSA", key, certificate));
            generator.addCertificate(certificate);
            byte[] signature = generator.generate(new CMSProcessableByteArray(content), false)
                    .toASN1Structure().getEncoded(ASN1Encoding.DER);

            CMSSignedData written = new CMSSignedData(new CMSProcessableByteArray(content), signature);
            for (SignerInformation signer : written.getSignerInfos().getSigners()) {
                if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder()
                        .setProvider(bouncyCastle)
                        .build(certificate))) {
                    throw new GradleException("The signature does not match " + getCertificate().get());
                }
            }
            return signature;
        } catch (CMSException | OperatorCreationException | GeneralSecurityException e) {
            throw new GradleException("Cannot sign with " + getKey().get() + " and " + getCertificate().get()
                    + ": " + e.getMessage(), e);
        }
    }
}
