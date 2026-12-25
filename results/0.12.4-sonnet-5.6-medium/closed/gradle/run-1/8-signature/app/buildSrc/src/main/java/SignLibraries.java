import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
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
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/** Lists the libraries embedded in the runnable jar and signs that list (detached CMS, DER). */
@DisableCachingByDefault(because = "Signs afresh each time, so that the password is always checked")
public abstract class SignLibraries extends DefaultTask {

    private static final BouncyCastleProvider BC = new BouncyCastleProvider();

    @InputFile
    public abstract RegularFileProperty getJar();

    @InputFile
    public abstract RegularFileProperty getKey();

    @InputFile
    public abstract RegularFileProperty getCertificate();

    /** Internal, so that Gradle records nothing about it. */
    @Internal
    public abstract Property<String> getPassword();

    @OutputFile
    public abstract RegularFileProperty getList();

    @OutputFile
    public abstract RegularFileProperty getSignature();

    @TaskAction
    public void sign() throws IOException, CMSException, OperatorCreationException, java.security.GeneralSecurityException {
        File list = getList().get().getAsFile();
        File signature = getSignature().get().getAsFile();
        // Whatever goes wrong below, the files of an earlier build must not stay next to this jar.
        Files.deleteIfExists(list.toPath());
        Files.deleteIfExists(signature.toPath());

        PrivateKey key = readKey();
        X509CertificateHolder certificate = readCertificate();
        byte[] content = json(libraries(getJar().get().getAsFile())).getBytes(StandardCharsets.UTF_8);
        byte[] signed = signature(content, key, certificate);

        Files.write(list.toPath(), content);
        Files.write(signature.toPath(), signed);
    }

    private PrivateKey readKey() throws IOException {
        File file = getKey().get().getAsFile();
        try (PEMParser pem = new PEMParser(new FileReader(file, StandardCharsets.US_ASCII))) {
            if (!(pem.readObject() instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
                throw new GradleException(file + " is not an encrypted PKCS#8 private key");
            }
            PrivateKeyInfo info;
            try {
                info = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                        .setProvider(BC)
                        .build(getPassword().get().toCharArray()));
            } catch (PKCSException | OperatorCreationException | RuntimeException e) {
                throw new GradleException("Cannot decrypt " + file
                        + ": wrong password? Set the SIGNING_PASSWORD environment variable.", e);
            }
            return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(info);
        }
    }

    private X509CertificateHolder readCertificate() throws IOException {
        File file = getCertificate().get().getAsFile();
        try (PEMParser pem = new PEMParser(new FileReader(file, StandardCharsets.US_ASCII))) {
            if (!(pem.readObject() instanceof X509CertificateHolder certificate)) {
                throw new GradleException(file + " is not a PEM certificate");
            }
            return certificate;
        }
    }

    /** The SHA-256 of each library in the jar, sorted by file name. Read from the jar itself. */
    private static Map<String, String> libraries(File jar) throws IOException, NoSuchAlgorithmException {
        Map<String, String> libraries = new TreeMap<>();
        try (JarFile archive = new JarFile(jar)) {
            for (JarEntry entry : archive.stream().toList()) {
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar")) {
                    try (InputStream in = archive.getInputStream(entry)) {
                        byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        libraries.put(name.substring("BOOT-INF/lib/".length()), HexFormat.of().formatHex(digest));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new GradleException("No library found in " + jar);
        }
        return libraries;
    }

    private static String json(Map<String, String> libraries) {
        List<String> items = new ArrayList<>();
        libraries.forEach((file, sha256) -> items.add(
                "  {\"file\": \"" + file.replace("\\", "\\\\").replace("\"", "\\\"") + "\", \"sha256\": \"" + sha256 + "\"}"));
        return "[\n" + String.join(",\n", items) + "\n]\n";
    }

    private static byte[] signature(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws IOException, CMSException, OperatorCreationException, java.security.GeneralSecurityException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        // false: detached, the content is not copied into the signature
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);
        byte[] der = signed.getEncoded(ASN1Encoding.DER);

        // Fails the build if, say, the key and the certificate do not belong together.
        CMSSignedData check = new CMSSignedData(new CMSProcessableByteArray(content), der);
        for (SignerInformation signer : check.getSignerInfos()) {
            boolean valid;
            try {
                valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate));
            } catch (CMSException e) {
                throw new GradleException("The signature does not verify: does the certificate match the key?", e);
            }
            if (!valid) {
                throw new GradleException("The signature does not verify: does the certificate match the key?");
            }
        }
        return der;
    }
}
