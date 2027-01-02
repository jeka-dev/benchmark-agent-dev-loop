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
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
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
import tools.jackson.databind.node.ArrayNode;

/** Lists the libraries embedded in the runnable jar, and signs that list (detached CMS signature). */
@UntrackedTask(because = "It must always check the password, which Gradle must not record as an input")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES_DIRECTORY = "BOOT-INF/lib/";

    // Passed explicitly rather than registered, to leave the JVM of the Gradle daemon untouched.
    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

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
    public abstract RegularFileProperty getLibrariesFile();

    @OutputFile
    public abstract RegularFileProperty getSignatureFile();

    @TaskAction
    void sign() throws IOException, GeneralSecurityException {
        Path librariesFile = getLibrariesFile().get().getAsFile().toPath();
        Path signatureFile = getSignatureFile().get().getAsFile().toPath();
        // If anything fails below, don't leave files describing a previous jar.
        Files.deleteIfExists(librariesFile);
        Files.deleteIfExists(signatureFile);

        PrivateKey key = readPrivateKey(getPrivateKey().get().getAsFile());
        X509CertificateHolder certificate = readCertificate(getCertificate().get().getAsFile());
        byte[] libraries = listLibraries(getJar().get().getAsFile());
        byte[] signature = sign(libraries, key, certificate);

        Files.write(librariesFile, libraries);
        Files.write(signatureFile, signature);
    }

    private static byte[] listLibraries(File jar) throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar)) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARIES_DIRECTORY)) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        hashes.put(
                                entry.getName().substring(LIBRARIES_DIRECTORY.length()),
                                HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        JsonMapper json = JsonMapper.builder().build();
        ArrayNode libraries = json.createArrayNode();
        hashes.forEach((file, sha256) -> libraries.addObject().put("file", file).put("sha256", sha256));
        return json.writerWithDefaultPrettyPrinter().writeValueAsString(libraries)
                .getBytes(StandardCharsets.UTF_8);
    }

    private PrivateKey readPrivateKey(File file) throws IOException {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encryptedKey)) {
            throw new GradleException(file + " is not an encrypted PKCS#8 private key");
        }
        try {
            return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(
                    encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(PROVIDER)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | OperatorCreationException | IOException | RuntimeException e) {
            // A wrong password shows up as a decryption error or, by chance, as an unreadable key.
            throw new GradleException(
                    "Cannot decrypt " + file + ": is the password in SIGNING_PASSWORD right?", e);
        }
    }

    private static X509CertificateHolder readCertificate(File file) throws IOException {
        if (readPem(file) instanceof X509CertificateHolder certificate) {
            return certificate;
        }
        throw new GradleException(file + " is not a certificate");
    }

    private static Object readPem(File file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.US_ASCII);
                PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws IOException, GeneralSecurityException {
        try {
            CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                    new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build())
                    .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key),
                            certificate));
            generator.addCertificates(new JcaCertStore(List.of(certificate)));
            // false: detached, the signature doesn't contain the signed file.
            CMSSignedData signature = generator.generate(new CMSProcessableByteArray(content), false);

            for (SignerInformation signer : signature.getSignerInfos()) {
                if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder()
                        .setProvider(PROVIDER).build(certificate))) {
                    throw new GradleException("The private key and the certificate do not match");
                }
            }
            return signature.toASN1Structure().getEncoded(ASN1Encoding.DER);
        } catch (CMSException | OperatorCreationException e) {
            throw new GradleException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }
}
