import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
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

/** Lists the libraries embedded in the runnable jar, and signs that list. */
// Always runs: the password is checked on every build, and no trace of it is kept.
@UntrackedTask(because = "the signature must be made with the current password")
public abstract class SignLibraries extends DefaultTask {

    @InputFile
    public abstract RegularFileProperty getJar();

    @InputFile
    public abstract RegularFileProperty getKey();

    @InputFile
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getLibraryList();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    public void sign() throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        Path list = getLibraryList().get().getAsFile().toPath();
        Path signature = getSignature().get().getAsFile().toPath();
        // A failure must not leave the files of an earlier build next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        byte[] content = listLibraries().getBytes(StandardCharsets.UTF_8);
        byte[] signed = signDetached(content);

        Files.write(list, content);
        Files.write(signature, signed);
    }

    private String listLibraries() throws IOException, GeneralSecurityException {
        var hashes = new TreeMap<String, String>();
        try (var jar = new ZipFile(getJar().get().getAsFile())) {
            // Spring Boot puts the embedded libraries in BOOT-INF/lib.
            var libraries = jar.stream()
                    .filter(e -> !e.isDirectory() && e.getName().startsWith("BOOT-INF/lib/"))
                    .toList();
            for (var library : libraries) {
                try (InputStream in = jar.getInputStream(library)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    String name = library.getName().substring("BOOT-INF/lib/".length());
                    hashes.put(name, HexFormat.of().formatHex(hash));
                }
            }
        }
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(escape(e.getKey()), e.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private byte[] signDetached(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        var provider = new BouncyCastleProvider();
        PrivateKey key = readKey(provider);
        var certificate = (X509CertificateHolder) readPem(getCertificate());

        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(provider).build();
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        // false: detached, the signed content is not copied into the signature.
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);

        verify(content, signed, certificate, provider);
        return signed.toASN1Structure().getEncoded(ASN1Encoding.DER);
    }

    /** Catches a key that does not belong to the certificate, which would give a useless signature. */
    private static void verify(byte[] content, CMSSignedData signed, X509CertificateHolder certificate,
            BouncyCastleProvider provider) {
        try {
            var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
            var signerInfo = new CMSSignedData(new CMSProcessableByteArray(content), signed.toASN1Structure())
                    .getSignerInfos().getSigners().iterator().next();
            if (!signerInfo.verify(verifier)) {
                throw new GradleException("The private key does not match the certificate");
            }
        } catch (CMSException | OperatorCreationException | GeneralSecurityException e) {
            throw new GradleException("The signature cannot be verified with the certificate: " + e.getMessage(), e);
        }
    }

    private PrivateKey readKey(BouncyCastleProvider provider) throws IOException {
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(getKey());
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(getPassword().get().toCharArray());
            PrivateKeyInfo info = encrypted.decryptPrivateKeyInfo(decryptor);
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(info);
        } catch (OperatorCreationException | PKCSException | IOException | RuntimeException e) {
            // A wrong password shows up as bad padding or as unreadable key data.
            throw new GradleException(
                    "Cannot decrypt the signing key. Check the password in SIGNING_PASSWORD.", e);
        }
    }

    private static Object readPem(RegularFileProperty file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.get().getAsFile().toPath(), StandardCharsets.US_ASCII);
                var parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }
}
