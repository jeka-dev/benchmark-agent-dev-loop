import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;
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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the signed list of the libraries embedded in the runnable jar, next to this jar. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class Libraries extends KBean {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";
    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";

    private final BouncyCastleProvider provider = new BouncyCastleProvider();

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-libraries", () -> signLibraries(project.artifactLocator.getMainArtifactPath()));
    }

    private void signLibraries(Path jar) {
        JkPathFile list = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signature = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // A failure must not leave the files of a previous jar beside the new one.
        list.deleteIfExists();
        signature.deleteIfExists();
        try {
            Map<String, String> checksums = libraryChecksums(jar);
            byte[] json = toJson(checksums).getBytes(StandardCharsets.UTF_8);
            byte[] signed = sign(json);
            list.write(json);
            signature.write(signed);
            JkLog.info("%s libraries listed and signed.", checksums.size());
        } catch (Exception e) {
            throw new IllegalStateException("Can't sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** The SHA-256 of the libraries, by file name, in alphabetical order. */
    private static Map<String, String> libraryChecksums(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> checksums = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARY_DIR) && entry.getName().endsWith(".jar")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        checksums.put(entry.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(digest));
                    }
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new IllegalStateException("no library found in " + jar);
        }
        return checksums;
    }

    private static String toJson(Map<String, String> checksums) {
        // The file names of libraries need no JSON escaping.
        return checksums.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    /** Returns a detached CMS signature, in DER format. */
    private byte[] sign(byte[] content) throws Exception {
        Path signingDir = getBaseDir().resolve("signing");
        PrivateKey key = readKey(signingDir.resolve("key.pem"));
        X509CertificateHolder certificate = readPem(signingDir.resolve("certificate.pem"), X509CertificateHolder.class);

        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails if the certificate is expired, or is not the one of the key.
        for (SignerInformation info : signedData.getSignerInfos()) {
            if (!info.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
                throw new IllegalStateException("signing/key.pem is not the key of signing/certificate.pem");
            }
        }
        return signedData.toASN1Structure().getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readKey(Path file) throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        try {
            PrivateKeyInfo decrypted = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(decrypted);
        } catch (Exception e) { // depends on what the wrong password decrypts to
            throw new IllegalStateException("can't decrypt " + file + ", check the password in the environment variable "
                    + PASSWORD_VARIABLE, e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
