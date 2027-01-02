package com.example.gradle;

import groovy.json.JsonOutput;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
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
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;

/** Lists the libraries embedded in a Spring Boot jar, and signs this list. */
@UntrackedTask(because = "The password must be checked by every build, and not be recorded by Gradle as an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES = "BOOT-INF/lib/";

    private static final Provider PROVIDER = new BouncyCastleProvider();

    @InputFile
    public abstract RegularFileProperty getJar();

    /** Encrypted PKCS#8 private key, in PEM format. */
    @InputFile
    public abstract RegularFileProperty getKey();

    /** X.509 certificate of the key, in PEM format. */
    @InputFile
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibraries();

    /** Detached CMS signature of the list, in DER format. */
    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    void sign() throws IOException, GeneralSecurityException {
        Path libraries = getLibraries().get().getAsFile().toPath();
        Path signature = getSignature().get().getAsFile().toPath();
        // A failure must not leave the files of a previous jar next to the new one.
        Files.deleteIfExists(libraries);
        Files.deleteIfExists(signature);

        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(getCertificate(), X509CertificateHolder.class);
        byte[] list = JsonOutput.toJson(listLibraries()).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(list, key, certificate);

        Files.write(libraries, list);
        Files.write(signature, signed);
    }

    private List<Map<String, String>> listLibraries() throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile jar = new ZipFile(getJar().get().getAsFile())) {
            for (ZipEntry entry : jar.stream().toList()) {
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARIES)) {
                    try (InputStream content = jar.getInputStream(entry)) {
                        hashes.put(entry.getName().substring(LIBRARIES.length()), sha256(content));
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

    private static String sha256(InputStream content) throws IOException, GeneralSecurityException {
        DigestInputStream digest = new DigestInputStream(content, MessageDigest.getInstance("SHA-256"));
        digest.transferTo(OutputStream.nullOutputStream());
        return HexFormat.of().formatHex(digest.getMessageDigest().digest());
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(PROVIDER)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | OperatorCreationException | IOException | RuntimeException e) {
            throw new GradleException("Cannot decrypt " + getKey().get()
                    + ": wrong password? It is read from the environment variable SIGNING_PASSWORD.", e);
        }
    }

    private static <T> T readPem(RegularFileProperty property, Class<T> type) throws IOException {
        File file = property.get().getAsFile();
        try (Reader reader = Files.newBufferedReader(file.toPath()); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new GradleException(file + " does not hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder holder)
            throws IOException, GeneralSecurityException {
        try {
            var certificate = new JcaX509CertificateConverter().setProvider(PROVIDER).getCertificate(holder);
            CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                    new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build())
                    .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key), certificate));
            generator.addCertificates(new JcaCertStore(List.of(certificate)));
            CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);

            SignerInformation signer = signed.getSignerInfos().iterator().next();
            if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate))) {
                throw new GradleException(getCertificate().get() + " is not the certificate of " + getKey().get());
            }
            // Bouncy Castle encodes in BER unless told otherwise.
            return signed.toASN1Structure().getEncoded(ASN1Encoding.DER);
        } catch (CMSException | OperatorCreationException e) {
            throw new GradleException("Cannot sign the list of libraries with " + getKey().get()
                    + " and " + getCertificate().get() + ": " + e.getMessage(), e);
        }
    }
}
