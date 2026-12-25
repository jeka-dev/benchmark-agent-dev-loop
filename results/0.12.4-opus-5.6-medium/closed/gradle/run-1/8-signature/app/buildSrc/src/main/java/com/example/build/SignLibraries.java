package com.example.build;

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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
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
import org.bouncycastle.operator.OperatorException;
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

/** Lists the libraries embedded in a runnable jar, and signs this list (detached CMS signature, DER). */
@UntrackedTask(because = "the password must be checked by every build, and Gradle would store it if it were an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES_DIRECTORY = "BOOT-INF/lib/";
    private static final BouncyCastleProvider BOUNCY_CASTLE = new BouncyCastleProvider();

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
    public abstract RegularFileProperty getLibrariesFile();

    @OutputFile
    public abstract RegularFileProperty getSignatureFile();

    @TaskAction
    void sign() throws IOException, GeneralSecurityException {
        Path librariesFile = getLibrariesFile().get().getAsFile().toPath();
        Path signatureFile = getSignatureFile().get().getAsFile().toPath();
        // A failure must not leave the files of a previous build next to the new jar.
        Files.deleteIfExists(librariesFile);
        Files.deleteIfExists(signatureFile);

        PrivateKey key = readKey(getKey().get().getAsFile());
        X509CertificateHolder certificate = readCertificate(getCertificate().get().getAsFile());
        byte[] content = JsonOutput.prettyPrint(JsonOutput.toJson(listLibraries()))
                .getBytes(StandardCharsets.UTF_8);
        byte[] signature = sign(content, key, certificate);

        Files.write(librariesFile, content);
        Files.write(signatureFile, signature);
    }

    private List<Map<String, String>> listLibraries() throws IOException, GeneralSecurityException {
        SortedMap<String, String> hashes = new TreeMap<>();
        try (ZipFile jar = new ZipFile(getJar().get().getAsFile())) {
            for (ZipEntry entry : Collections.list(jar.entries())) {
                if (entry.getName().startsWith(LIBRARIES_DIRECTORY) && !entry.isDirectory()) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        hashes.put(entry.getName().substring(LIBRARIES_DIRECTORY.length()), sha256(in));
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

    private static String sha256(InputStream in) throws IOException, GeneralSecurityException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        new DigestInputStream(in, digest).transferTo(OutputStream.nullOutputStream());
        return HexFormat.of().formatHex(digest.digest());
    }

    private PrivateKey readKey(File file) throws IOException {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new GradleException(file + " is not an encrypted PKCS#8 private key");
        }
        try {
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(
                    encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(BOUNCY_CASTLE)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | OperatorException | IOException | RuntimeException e) {
            // Depending on the bytes it gives, a wrong password fails when decrypting or when parsing the result.
            throw new GradleException(
                    "Cannot decrypt " + file + ": the password (SIGNING_PASSWORD) is probably wrong", e);
        }
    }

    private static X509CertificateHolder readCertificate(File file) throws IOException {
        if (readPem(file) instanceof X509CertificateHolder certificate) {
            return certificate;
        }
        throw new GradleException(file + " is not a certificate");
    }

    private static Object readPem(File file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath()); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws IOException {
        try {
            CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                    new JcaDigestCalculatorProviderBuilder().setProvider(BOUNCY_CASTLE).build())
                    .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BOUNCY_CASTLE).build(key),
                            certificate));
            generator.addCertificate(certificate);
            CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

            // Detects a key that is not the one of the certificate, or a certificate that is not valid now.
            for (SignerInformation signer : signedData.getSignerInfos()) {
                if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder()
                        .setProvider(BOUNCY_CASTLE).build(certificate))) {
                    throw new GradleException("The signing key does not match the certificate");
                }
            }
            return signedData.getEncoded("DER");
        } catch (CMSException | OperatorException | GeneralSecurityException e) {
            throw new GradleException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }
}
