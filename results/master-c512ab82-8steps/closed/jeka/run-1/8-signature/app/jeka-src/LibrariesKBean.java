import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.OperatorException;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@JkDoc("Writes the list of the libraries embedded in the runnable jar next to it, in libraries.json, and signs this file.")
// Library for the build only: it is not a dependency of the application
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesKBean extends KBean {

    private static final String KEY = "signing/key.pem";

    private static final String CERTIFICATE = "signing/certificate.pem";

    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";

    private static final String DEFAULT_PASSWORD = "library-demo";

    /** Where Spring Boot embeds the libraries in the jar. */
    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider bouncyCastle = new BouncyCastleProvider();

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-libraries",
                () -> signLibraries(project.artifactLocator.getMainArtifactPath()));
    }

    private void signLibraries(Path jar) {
        JkPathFile list = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signature = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // On failure, no file of a previous jar must remain
        list.deleteIfExists();
        signature.deleteIfExists();
        try {
            Map<String, String> checksums = checksumLibraries(jar);
            byte[] content = toJson(checksums).getBytes(StandardCharsets.UTF_8);
            byte[] signed = sign(content);
            Files.write(list.get(), content);
            Files.write(signature.get(), signed);
            JkLog.info("%s libraries listed in %s, signed.", checksums.size(), list.get().getFileName());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorException | CMSException e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** Returns the SHA-256 of the libraries of the jar by file name, sorted. */
    private static Map<String, String> checksumLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> checksums = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES_DIR) && !entry.isDirectory()) {
                    try (InputStream library = zip.getInputStream(entry)) {
                        byte[] sha256 = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                        checksums.put(entry.getName().substring(LIBRARIES_DIR.length()),
                                HexFormat.of().formatHex(sha256));
                    }
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        return checksums;
    }

    private static String toJson(Map<String, String> checksums) {
        return checksums.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}"
                        .formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    /** Returns a detached CMS signature, in DER format, including the certificate. */
    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorException, CMSException {
        X509CertificateHolder certificate = readPem(CERTIFICATE, X509CertificateHolder.class);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder().setProvider(bouncyCastle)
                .build("SHA256withRSA", readPrivateKey(), certificate));
        generator.addCertificate(certificate);
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails if the key is not the one of the certificate
        for (SignerInformation signer : signedData.getSignerInfos()) {
            if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(bouncyCastle)
                    .build(certificate))) {
                throw new IllegalStateException(KEY + " is not the private key of " + CERTIFICATE);
            }
        }
        return signedData.getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readPrivateKey() throws IOException, OperatorException {
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(KEY, PKCS8EncryptedPrivateKeyInfo.class);
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        try {
            PrivateKeyInfo key = encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(bouncyCastle).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(bouncyCastle).getPrivateKey(key);
        } catch (PKCSException | IOException e) {
            throw new IllegalStateException("Cannot decrypt " + KEY + ": wrong password? It is the value of the "
                    + PASSWORD_VARIABLE + " environment variable, or a default one when it is not set", e);
        }
    }

    private <T> T readPem(String file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(getBaseDir().resolve(file)))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " does not contain a " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
