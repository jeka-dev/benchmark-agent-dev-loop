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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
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
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;

/** Lists the libraries embedded in an executable jar, and signs this list with a detached CMS signature. */
@UntrackedTask(because = "The password must be checked by every build, and must not be recorded by Gradle")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES_DIRECTORY = "BOOT-INF/lib/";

    private final BouncyCastleProvider provider = new BouncyCastleProvider();

    @InputFile
    public abstract RegularFileProperty getJar();

    /** Encrypted PKCS#8 private key, in PEM format. */
    @InputFile
    public abstract RegularFileProperty getPrivateKey();

    /** Certificate of the private key, in PEM format. */
    @InputFile
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibrariesFile();

    @OutputFile
    public abstract RegularFileProperty getSignatureFile();

    @TaskAction
    void sign() throws IOException {
        Path librariesFile = getLibrariesFile().get().getAsFile().toPath();
        Path signatureFile = getSignatureFile().get().getAsFile().toPath();
        // If anything fails, do not leave the files of a previous build next to the new jar.
        Files.deleteIfExists(librariesFile);
        Files.deleteIfExists(signatureFile);

        byte[] libraries = JsonOutput.toJson(listLibraries()).getBytes(StandardCharsets.UTF_8);
        byte[] signature = sign(libraries, readPrivateKey(), readCertificate());

        Files.write(librariesFile, libraries);
        Files.write(signatureFile, signature);
    }

    private List<Map<String, String>> listLibraries() throws IOException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile jar = new ZipFile(getJar().get().getAsFile())) {
            for (Enumeration<? extends ZipEntry> entries = jar.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARIES_DIRECTORY)) {
                    try (InputStream library = jar.getInputStream(entry)) {
                        hashes.put(entry.getName().substring(LIBRARIES_DIRECTORY.length()), sha256(library));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No library found in " + getJar().get());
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

    private static String sha256(InputStream content) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            new DigestInputStream(content, digest).transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private PrivateKey readPrivateKey() throws IOException {
        File file = getPrivateKey().get().getAsFile();
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(getPassword().get().toCharArray());
            return new JcaPEMKeyConverter()
                    .setProvider(provider)
                    .getPrivateKey(encryptedKey.decryptPrivateKeyInfo(decryptor));
        } catch (PKCSException | OperatorCreationException | IOException e) {
            throw new GradleException("Cannot decrypt " + file + ": is the password (SIGNING_PASSWORD) right?", e);
        }
    }

    private X509CertificateHolder readCertificate() throws IOException {
        return readPem(getCertificate().get().getAsFile(), X509CertificateHolder.class);
    }

    private static <T> T readPem(File file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath()); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new GradleException(file + " does not hold a " + type.getSimpleName() + " in PEM format");
            }
            return type.cast(content);
        }
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws IOException {
        try {
            ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
            var digests = new JcaDigestCalculatorProviderBuilder().setProvider(provider).build();
            CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
            generator.addCertificate(certificate);
            boolean encapsulate = false; // detached signature
            CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), encapsulate);

            // Detects a certificate which is not the one of the key, or which is not valid at this date.
            var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
            for (SignerInformation signerInformation : signedData.getSignerInfos()) {
                if (!signerInformation.verify(verifier)) {
                    throw new GradleException(mismatch());
                }
            }
            return signedData.getEncoded(ASN1Encoding.DER);
        } catch (CMSException | OperatorCreationException | CertificateException e) {
            throw new GradleException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private String mismatch() {
        return getCertificate().get() + " is not the certificate of " + getPrivateKey().get();
    }
}
