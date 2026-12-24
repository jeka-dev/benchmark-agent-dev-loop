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
import java.security.Provider;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Lists the libraries embedded in the runnable jar and signs the list. Untracked, so that it is
 * never skipped as up to date: a wrong password must fail every build of the jar.
 */
@UntrackedTask(because = "The list is signed again each time the jar is built")
public abstract class SignLibraries extends DefaultTask {

    private static final String LIBRARIES_PREFIX = "BOOT-INF/lib/";

    @InputFile
    public abstract RegularFileProperty getJar();

    @InputFile
    public abstract RegularFileProperty getKey();

    @InputFile
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getList();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    public void sign() throws Exception {
        Path list = getList().get().getAsFile().toPath();
        Path signature = getSignature().get().getAsFile().toPath();
        // A failed build must not leave the files of an earlier one next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        byte[] content = JsonMapper.builder().build()
                .writeValueAsString(libraries(getJar().get().getAsFile().toPath()))
                .getBytes(StandardCharsets.UTF_8);
        byte[] signed = signDetached(content);

        Files.write(list, content);
        Files.write(signature, signed);
    }

    private static List<Map<String, String>> libraries(Path jar) throws IOException, NoSuchAlgorithmException {
        var hashes = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName();
                if (entry.isDirectory() || !name.startsWith(LIBRARIES_PREFIX) || !name.endsWith(".jar")) {
                    continue;
                }
                var digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = new DigestInputStream(zip.getInputStream(entry), digest)) {
                    in.transferTo(OutputStream.nullOutputStream());
                }
                hashes.put(name.substring(LIBRARIES_PREFIX.length()), HexFormat.of().formatHex(digest.digest()));
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        return hashes.entrySet().stream()
                .map(library -> {
                    Map<String, String> json = new LinkedHashMap<>();
                    json.put("file", library.getKey());
                    json.put("sha256", library.getValue());
                    return json;
                })
                .toList();
    }

    private byte[] signDetached(byte[] content)
            throws IOException, OperatorCreationException, CMSException, java.security.cert.CertificateException {
        Provider provider = new BouncyCastleProvider();
        X509CertificateHolder certificate = readPem(getCertificate(), X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA")
                .setProvider(provider)
                .build(privateKey(provider));

        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(signer, certificate));
        generator.addCertificate(certificate);
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false)
                .getEncoded(ASN1Encoding.DER);

        // Catches a key that does not belong to the certificate, or a certificate that has expired.
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
        var signed = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        for (SignerInformation information : signed.getSignerInfos()) {
            if (!information.verify(verifier)) {
                throw new GradleException("The private key does not match the certificate");
            }
        }
        return signature;
    }

    private PrivateKey privateKey(Provider provider) throws IOException, OperatorCreationException {
        var encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(getPassword().get().toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (PKCSException e) {
            throw new GradleException("Cannot decrypt the signing key: wrong password? "
                    + "It is read from the environment variable SIGNING_PASSWORD.", e);
        }
    }

    private static <T> T readPem(RegularFileProperty file, Class<T> type) throws IOException {
        Path path = file.get().getAsFile().toPath();
        try (Reader reader = Files.newBufferedReader(path); var parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new GradleException(path + " does not hold a " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }
}
