import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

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

import tools.jackson.databind.json.JsonMapper;

/** Lists the libraries embedded in the runnable jar and signs that list. */
public abstract class SignLibraries extends DefaultTask {

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getJar();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getKey();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getCertificate();

    // Internal, so that Gradle never records the password.
    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getList();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    public void sign() throws Exception {
        File list = getList().get().getAsFile();
        File signature = getSignature().get().getAsFile();
        // If anything below fails, no list or signature of an earlier jar must remain next to the new one.
        Files.deleteIfExists(list.toPath());
        Files.deleteIfExists(signature.toPath());

        Provider bouncyCastle = new BouncyCastleProvider();
        X509CertificateHolder holder = (X509CertificateHolder) readPem(getCertificate().get().getAsFile());
        X509Certificate certificate = new JcaX509CertificateConverter()
                .setProvider(bouncyCastle).getCertificate(holder);
        PrivateKey key = readKey(bouncyCastle);

        byte[] content = JsonMapper.builder().build()
                .writeValueAsBytes(libraries(getJar().get().getAsFile()));
        byte[] signed = signDetached(content, key, certificate, holder, bouncyCastle);

        Files.write(list.toPath(), content);
        Files.write(signature.toPath(), signed);
    }

    private static List<Map<String, String>> libraries(File jar) throws IOException, NoSuchAlgorithmException {
        var hashes = new TreeMap<String, String>();
        try (ZipFile archive = new ZipFile(jar)) {
            for (ZipEntry entry : archive.stream().toList()) {
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar")) {
                    try (InputStream in = archive.getInputStream(entry)) {
                        byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        hashes.put(name.substring(name.lastIndexOf('/') + 1), HexFormat.of().formatHex(digest));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        return hashes.entrySet().stream()
                // TreeMap order is by file name. "file" is written before "sha256".
                .map(e -> {
                    Map<String, String> library = new java.util.LinkedHashMap<>();
                    library.put("file", e.getKey());
                    library.put("sha256", e.getValue());
                    return library;
                })
                .toList();
    }

    private static Object readPem(File file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.US_ASCII);
                PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private PrivateKey readKey(Provider provider) throws IOException {
        File file = getKey().get().getAsFile();
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new GradleException(file + " is not an encrypted PKCS#8 private key");
        }
        try {
            PrivateKeyInfo info = encrypted.decryptPrivateKeyInfo(new JcePKCSPBEInputDecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(getPassword().get().toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(info);
        } catch (PKCSException | IOException e) {
            throw new GradleException("Cannot decrypt " + file + ": wrong password? Set SIGNING_PASSWORD.", e);
        }
    }

    private static byte[] signDetached(byte[] content, PrivateKey key, X509Certificate certificate,
            X509CertificateHolder holder, Provider provider)
            throws OperatorCreationException, CMSException, IOException, java.security.cert.CertificateException {
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(signer, certificate));
        generator.addCertificate(holder);
        // false: detached, the content is not copied into the signature.
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false).getEncoded(ASN1Encoding.DER);

        // Catches a key that does not belong to the certificate.
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(holder);
        for (SignerInformation info : new CMSSignedData(new CMSProcessableByteArray(content), der)
                .getSignerInfos()) {
            if (!info.verify(verifier)) {
                throw new GradleException("The signature does not verify: does the key match the certificate?");
            }
        }
        return der;
    }
}
