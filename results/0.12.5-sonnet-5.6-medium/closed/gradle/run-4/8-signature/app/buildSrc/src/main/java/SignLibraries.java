import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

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

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;

/** Lists the libraries embedded in the runnable jar and signs that list. */
@UntrackedTask(because = "the password must be checked, and the list signed again, on every build")
public abstract class SignLibraries extends DefaultTask {

    // Not registered in the global security providers, which the Gradle daemon shares between builds.
    private static final Provider BC = new BouncyCastleProvider();

    @InputFile
    public abstract RegularFileProperty getJar();

    @InputFile
    public abstract RegularFileProperty getKey();

    @InputFile
    public abstract RegularFileProperty getCertificate();

    @Internal
    public abstract Property<String> getPassword();

    @TaskAction
    public void sign() throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        File jar = getJar().get().getAsFile();
        File list = new File(jar.getParentFile(), "libraries.json");
        File signature = new File(jar.getParentFile(), "libraries.json.p7s");
        // A failed run must not leave an earlier list next to a newer jar.
        Files.deleteIfExists(list.toPath());
        Files.deleteIfExists(signature.toPath());

        byte[] content = describeLibraries(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = signDetached(content);
        Files.write(list.toPath(), content);
        Files.write(signature.toPath(), signed);
    }

    /** Reads the jar itself, so the list is what was actually packaged. */
    private static String describeLibraries(File jar) throws IOException, NoSuchAlgorithmException {
        var hashes = new TreeMap<String, String>();
        try (var archive = new JarFile(jar)) {
            List<JarEntry> libraries = archive.stream()
                    .filter(entry -> entry.getName().startsWith("BOOT-INF/lib/") && entry.getName().endsWith(".jar"))
                    .toList();
            for (JarEntry entry : libraries) {
                try (InputStream in = archive.getInputStream(entry)) {
                    String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    hashes.put(name, HexFormat.of().formatHex(digest));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new GradleException("No embedded libraries found in " + jar);
        }
        // Library file names come from Maven artifacts and hold nothing that JSON needs escaped.
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"" + e.getKey() + "\", \"sha256\": \"" + e.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private byte[] signDetached(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(getCertificate(), X509CertificateHolder.class);

        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(BC).build();
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key);
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        var data = new CMSProcessableByteArray(content);
        byte[] der = generator.generate(data, false).getEncoded(ASN1Encoding.DER);

        // Catches a key that does not belong to the certificate.
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate);
        for (SignerInformation information : new CMSSignedData(data, der).getSignerInfos()) {
            if (!information.verify(verifier)) {
                throw new GradleException("The signature does not verify: do the key and certificate match?");
            }
        }
        return der;
    }

    private PrivateKey readKey() throws IOException {
        var encrypted = readPem(getKey(), PKCS8EncryptedPrivateKeyInfo.class);
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(BC)
                    .build(getPassword().get().toCharArray());
            return new JcaPEMKeyConverter().setProvider(BC)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (Exception e) {
            // A wrong password shows up as one of several exceptions, depending on the bytes it yields.
            throw new GradleException("Cannot decrypt the signing key: wrong password? "
                    + "Set the SIGNING_PASSWORD environment variable.", e);
        }
    }

    private static <T> T readPem(RegularFileProperty file, Class<T> type) throws IOException {
        File pem = file.get().getAsFile();
        try (var parser = new PEMParser(new FileReader(pem, StandardCharsets.US_ASCII))) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new GradleException(pem + " does not contain a " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }
}
