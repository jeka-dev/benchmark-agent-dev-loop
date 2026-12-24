import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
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
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@JkDoc("Writes the signed list of the libraries embedded in the jar, next to it: libraries.json and libraries.json.p7s.")
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87") // for the build only: not a dependency of the application
class Signing extends KBean {

    private static final String KEY = "signing/key.pem";
    private static final String CERTIFICATE = "signing/certificate.pem";
    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    // Passed explicitly rather than registered in the JVM, that other build tasks share
    private static final Provider BOUNCY_CASTLE = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-libraries", () -> {
            try {
                signLibraries(project.artifactLocator.getMainArtifactPath());
            } catch (IOException | GeneralSecurityException | OperatorCreationException | CMSException e) {
                throw new IllegalStateException("Can't sign the list of libraries: " + e.getMessage(), e);
            }
        });
    }

    private void signLibraries(Path jar)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // If this task fails, don't leave the files of a previous build next to the new jar
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(CERTIFICATE, X509CertificateHolder.class);
        List<Library> libraries = readLibraries(jar);
        byte[] content = new JsonMapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
        byte[] signed = sign(content, key, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
        JkLog.info("%s libraries listed in %s, signed in %s.", libraries.size(), list.getFileName(),
                signature.getFileName());
    }

    private static List<Library> readLibraries(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARY_DIR) && !entry.isDirectory()) {
                    try (InputStream library = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                        libraries.add(new Library(entry.getName().substring(LIBRARY_DIR.length()),
                                HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARY_DIR + " of " + jar);
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    /** Returns the detached CMS signature of the content, in DER, with the certificate. */
    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder().setProvider(BOUNCY_CASTLE)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] signed = generator.generate(new CMSProcessableByteArray(content), false)
                .getEncoded(ASN1Encoding.DER);

        // Fails here if the key is not the one of the certificate
        SignerInformation signer = new CMSSignedData(new CMSProcessableByteArray(content), signed)
                .getSignerInfos().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BOUNCY_CASTLE).build(certificate))) {
            throw new IllegalStateException(KEY + " doesn't match " + CERTIFICATE);
        }
        return signed;
    }

    private PrivateKey readKey() throws IOException {
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(KEY, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(
                    encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                            .setProvider(BOUNCY_CASTLE).build(password.toCharArray())));
        } catch (PKCSException | IOException | OperatorCreationException e) {
            throw new IllegalStateException("Can't decrypt " + KEY + ": wrong password. Set the right one in the "
                    + PASSWORD_VARIABLE + " environment variable.", e);
        }
    }

    private <T> T readPem(String file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(getBaseDir().resolve(file));
                PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " is not a PEM file holding a " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
