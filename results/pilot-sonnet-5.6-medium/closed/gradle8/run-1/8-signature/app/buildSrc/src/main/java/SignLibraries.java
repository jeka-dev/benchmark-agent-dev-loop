import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.Collections;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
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
import org.gradle.work.DisableCachingByDefault;

/** Lists the libraries embedded in the runnable jar, and signs that list. */
@DisableCachingByDefault(because = "Signs with a secret key, and must check the password on every build")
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

    // Not an input, so that Gradle records nothing derived from it.
    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibraries();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    public void sign() throws Exception {
        File libraries = getLibraries().get().getAsFile();
        File signature = getSignature().get().getAsFile();
        // A failure must not leave the list or signature of an earlier jar next to the new one.
        Files.deleteIfExists(libraries.toPath());
        Files.deleteIfExists(signature.toPath());

        byte[] content = list(getJar().get().getAsFile());
        byte[] signed = signDetached(content);

        Files.write(libraries.toPath(), content);
        Files.write(signature.toPath(), signed);
    }

    private static byte[] list(File jar) throws IOException, GeneralSecurityException {
        var checksums = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar)) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                String name = entry.getName();
                if (entry.isDirectory() || !name.startsWith("BOOT-INF/lib/") || !name.endsWith(".jar")) {
                    continue;
                }
                try (InputStream input = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.readAllBytes());
                    checksums.put(name.substring("BOOT-INF/lib/".length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new GradleException("No library found in " + jar.getName());
        }
        var array = new ObjectMapper().createArrayNode();
        for (Map.Entry<String, String> library : checksums.entrySet()) {
            array.addObject().put("file", library.getKey()).put("sha256", library.getValue());
        }
        return array.toPrettyString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] signDetached(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        // Passed explicitly rather than registered, so that the Gradle daemon is left unchanged.
        Provider provider = new BouncyCastleProvider();
        PrivateKey key = readKey(provider);
        X509CertificateHolder certificate = readPem(getCertificate(), X509CertificateHolder.class);

        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(provider).build();
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificate(certificate);
        byte[] encoded = generator.generate(new CMSProcessableByteArray(content), false)
                .getEncoded(ASN1Encoding.DER);

        // Catches a key that does not belong to the certificate.
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
        SignerInformation written = new CMSSignedData(new CMSProcessableByteArray(content), encoded)
                .getSignerInfos().getSigners().iterator().next();
        if (!written.verify(verifier)) {
            throw new GradleException("The signature does not verify: does the key match the certificate?");
        }
        return encoded;
    }

    private PrivateKey readKey(Provider provider) throws IOException, OperatorCreationException {
        var encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        PrivateKeyInfo decrypted;
        try {
            decrypted = encrypted.decryptPrivateKeyInfo(new JcePKCSPBEInputDecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(getPassword().get().toCharArray()));
        } catch (PKCSException e) {
            throw new GradleException("Cannot decrypt the signing key: wrong password? "
                    + "It is read from the SIGNING_PASSWORD environment variable.", e);
        }
        return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(decrypted);
    }

    private static <T> T readPem(RegularFileProperty file, Class<T> type) throws IOException {
        File pem = file.get().getAsFile();
        try (Reader reader = Files.newBufferedReader(pem.toPath()); var parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new GradleException(pem.getName() + " does not contain the expected PEM object");
            }
            return type.cast(object);
        }
    }
}
