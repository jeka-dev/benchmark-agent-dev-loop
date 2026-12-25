package com.example.build;

import groovy.json.JsonOutput;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

/** Lists the libraries embedded in a Spring Boot jar, and signs this list (detached CMS signature, DER). */
@UntrackedTask(because = "The password must be checked by every build, and must not be recorded as a task input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES = "BOOT-INF/lib/";

    private final Provider bouncyCastle = new BouncyCastleProvider();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getJar();

    /** PEM file holding an encrypted PKCS#8 private key. */
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getKey();

    /** PEM file holding the certificate of the key. */
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibrariesFile();

    @OutputFile
    public abstract RegularFileProperty getSignatureFile();

    @TaskAction
    void sign() throws Exception {
        Path librariesFile = getLibrariesFile().get().getAsFile().toPath();
        Path signatureFile = getSignatureFile().get().getAsFile().toPath();
        // If this build fails, do not leave the files of a previous one next to the new jar.
        Files.deleteIfExists(librariesFile);
        Files.deleteIfExists(signatureFile);

        PrivateKey key = readKey();
        X509CertificateHolder certificate = readCertificate();
        byte[] libraries = JsonOutput.prettyPrint(JsonOutput.toJson(listLibraries()))
                .concat("\n").getBytes(StandardCharsets.UTF_8);
        byte[] signature = sign(libraries, key, certificate);

        Files.write(librariesFile, libraries);
        Files.write(signatureFile, signature);
    }

    private List<Map<String, String>> listLibraries() throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(getJar().get().getAsFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.getName().startsWith(LIBRARIES) && !entry.isDirectory()) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        hashes.put(entry.getName().substring(LIBRARIES.length()), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        List<Map<String, String>> libraries = new ArrayList<>();
        hashes.forEach((file, sha256) -> {
            Map<String, String> library = new LinkedHashMap<>();
            library.put("file", file);
            library.put("sha256", sha256);
            libraries.add(library);
        });
        return libraries;
    }

    private PrivateKey readKey() throws IOException, OperatorCreationException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                .setProvider(bouncyCastle)
                .build(getPassword().get().toCharArray());
        try {
            return new JcaPEMKeyConverter().setProvider(bouncyCastle)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (PKCSException | IOException | RuntimeException e) {
            // With a wrong password, decryption usually fails, but may also yield garbage instead of a key.
            throw new GradleException("Cannot decrypt " + getKey().get()
                    + ": is the password (environment variable SIGNING_PASSWORD) right?", e);
        }
    }

    private X509CertificateHolder readCertificate() throws IOException {
        return readPem(getCertificate(), X509CertificateHolder.class);
    }

    private static <T> T readPem(RegularFileProperty file, Class<T> type) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file.get().getAsFile().toPath());
                PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new GradleException(file.get() + " does not hold the expected PEM object: "
                        + type.getSimpleName());
            }
            return type.cast(content);
        }
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(bouncyCastle).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(bouncyCastle).build();
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificate(certificate);
        boolean encapsulate = false; // detached: the signature does not contain the signed file
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), encapsulate);
        verify(signed, certificate);
        // The default encoding is BER.
        return signed.getEncoded(ASN1Encoding.DER);
    }

    /** Fails if the certificate is not the one of the key, or was not valid at the time of signing. */
    private void verify(CMSSignedData signed, X509CertificateHolder certificate) throws Exception {
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(bouncyCastle).build(certificate);
        for (SignerInformation signer : signed.getSignerInfos()) {
            boolean valid;
            try {
                valid = signer.verify(verifier);
            } catch (CMSException e) {
                throw new GradleException("Cannot sign with " + getCertificate().get() + ": " + e.getMessage(), e);
            }
            if (!valid) {
                throw new GradleException(getCertificate().get() + " is not the certificate of " + getKey().get());
            }
        }
    }
}
