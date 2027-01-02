import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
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
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

import tools.jackson.databind.json.JsonMapper;

/** Lists the libraries embedded in the jar, with their SHA-256, and signs that list. */
public abstract class SignLibraryList extends DefaultTask {

    private static final String LIBRARIES = "BOOT-INF/lib/";

    @InputFile
    public abstract RegularFileProperty getJar();

    @InputFile
    public abstract RegularFileProperty getKey();

    @InputFile
    public abstract RegularFileProperty getCertificate();

    /** Internal, so that Gradle does not record it. */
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
        // A failure must not leave the files of an earlier build next to the new jar
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        byte[] content = JsonMapper.shared().writeValueAsBytes(libraries());
        byte[] signed = signature(content);
        Files.write(list, content);
        Files.write(signature, signed);
    }

    /** Read from the jar itself, so that the list is what is actually delivered. */
    private List<Map<String, String>> libraries() throws IOException, NoSuchAlgorithmException {
        var hashes = new TreeMap<String, String>();
        try (var jar = new ZipFile(getJar().get().getAsFile())) {
            for (ZipEntry entry : jar.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARIES)) {
                    continue;
                }
                var digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = jar.getInputStream(entry)) {
                    var buffer = new byte[8192];
                    for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                        digest.update(buffer, 0, read);
                    }
                }
                hashes.put(entry.getName().substring(LIBRARIES.length()), HexFormat.of().formatHex(digest.digest()));
            }
        }
        return hashes.entrySet().stream()
                .map(e -> {
                    // Keeps "file" before "sha256"
                    var library = new java.util.LinkedHashMap<String, String>();
                    library.put("file", e.getKey());
                    library.put("sha256", e.getValue());
                    return (Map<String, String>) library;
                })
                .toList();
    }

    /** A detached CMS signature in DER, with the certificate. */
    private byte[] signature(byte[] content) throws Exception {
        var provider = new BouncyCastleProvider();
        var certificate = (X509CertificateHolder) readPem(getCertificate());
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(privateKey(provider));

        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false)
                .toASN1Structure()
                .getEncoded(ASN1Encoding.DER);

        // Catches a key that does not belong to the certificate
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
        for (SignerInformation information : new CMSSignedData(new CMSProcessableByteArray(content), der)
                .getSignerInfos()) {
            if (!information.verify(verifier)) {
                throw new GradleException("The signature does not match the certificate");
            }
        }
        return der;
    }

    private PrivateKey privateKey(BouncyCastleProvider provider) throws IOException {
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(getKey());
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(getPassword().get().toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (Exception e) {
            throw new GradleException("Cannot decrypt the signing key: wrong password? "
                    + "It is read from SIGNING_PASSWORD.", e);
        }
    }

    private static Object readPem(RegularFileProperty file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.get().getAsFile().toPath(), StandardCharsets.US_ASCII);
                var parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }
}
