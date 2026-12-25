package com.example.library.build;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.DigestInputStream;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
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

/** Lists the libraries embedded in the runnable jar, and signs this list. */
@UntrackedTask(because = "A wrong password must fail the build even when the jar has not changed")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES = "BOOT-INF/lib/";

    /** Not registered globally, so as not to affect the rest of the build. */
    private final Provider provider = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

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
    public void sign() throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        File libraries = getLibrariesFile().get().getAsFile();
        File signature = getSignatureFile().get().getAsFile();
        // A failure must not leave the files of a previous jar next to the new one.
        Files.deleteIfExists(libraries.toPath());
        Files.deleteIfExists(signature.toPath());

        X509CertificateHolder certificate = readPem(getCertificate(), X509CertificateHolder.class);
        PrivateKey key = decryptKey();
        checkMatch(key, certificate);

        byte[] list = JsonMapper.shared().writeValueAsBytes(listLibraries());
        byte[] signed = sign(list, key, certificate);
        Files.write(libraries.toPath(), list);
        Files.write(signature.toPath(), signed);
    }

    private List<Library> listLibraries() throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile jar = new ZipFile(getJar().get().getAsFile())) {
            for (ZipEntry entry : jar.stream().toList()) {
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARIES)) {
                    libraries.add(new Library(entry.getName().substring(LIBRARIES.length()), sha256(jar, entry)));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new GradleException("No library found in " + getJar().get());
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    private static String sha256(ZipFile jar, ZipEntry entry) throws IOException, GeneralSecurityException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream content = new DigestInputStream(jar.getInputStream(entry), digest)) {
            content.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private PrivateKey decryptKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider)
                            .build(getPassword().get().toCharArray())));
        } catch (PKCSException | OperatorCreationException | IOException | RuntimeException e) {
            // Depending on the bytes it yields, a wrong password is detected when decrypting or when parsing.
            throw new GradleException("Cannot decrypt " + getKey().get()
                    + ": is the password (environment variable SIGNING_PASSWORD) right?", e);
        }
    }

    private void checkMatch(PrivateKey key, X509CertificateHolder holder) throws GeneralSecurityException {
        X509Certificate certificate = new JcaX509CertificateConverter().setProvider(provider).getCertificate(holder);
        if (!(key instanceof RSAKey privateKey) || !(certificate.getPublicKey() instanceof RSAKey publicKey)
                || !privateKey.getModulus().equals(publicKey.getModulus())) {
            throw new GradleException(getCertificate().get() + " is not the RSA certificate of " + getKey().get());
        }
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws OperatorCreationException, CMSException, IOException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificate(certificate);
        boolean encapsulate = false; // detached signature
        return generator.generate(new CMSProcessableByteArray(content), encapsulate)
                .toASN1Structure().getEncoded(ASN1Encoding.DER);
    }

    private static <T> T readPem(RegularFileProperty property, Class<T> type) throws IOException {
        File file = property.get().getAsFile();
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.US_ASCII);
                PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new GradleException(file + " does not contain a PEM " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
