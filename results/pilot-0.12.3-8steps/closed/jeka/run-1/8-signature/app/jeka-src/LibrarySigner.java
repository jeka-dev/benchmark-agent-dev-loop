import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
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

/** Writes the list of the libraries embedded in a Spring Boot jar, and its detached CMS signature, next to the jar. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87") // for the build only: not a dependency of the application
class LibrarySigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;
    private final String password;

    record Library(String file, String sha256) {
    }

    LibrarySigner(Path keyFile, Path certificateFile, String password) {
        this.keyFile = keyFile;
        this.certificateFile = certificateFile;
        this.password = password;
    }

    void sign(Path jar) {
        Path listFile = jar.resolveSibling("libraries.json");
        Path signatureFile = jar.resolveSibling("libraries.json.p7s");
        try {
            // If the task fails, don't leave the files of a previous jar
            Files.deleteIfExists(listFile);
            Files.deleteIfExists(signatureFile);

            List<Library> libraries = librariesOf(jar);
            byte[] list = JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
            byte[] signature = signatureOf(list);
            Files.write(listFile, list);
            Files.write(signatureFile, signature);
            JkLog.info("%s embedded libraries listed in %s, signed in %s.",
                    libraries.size(), listFile.getFileName(), signatureFile.getFileName());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign " + listFile + ": " + e.getMessage(), e);
        }
    }

    private static List<Library> librariesOf(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARIES_DIR)) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] sha256 = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.add(new Library(entry.getName().substring(LIBRARIES_DIR.length()),
                                HexFormat.of().formatHex(sha256)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    private byte[] signatureOf(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        PrivateKey key = readKey();
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSProcessableByteArray data = new CMSProcessableByteArray(content);
        byte[] signature = generator.generate(data, false).getEncoded(ASN1Encoding.DER);

        if (!isValid(new CMSSignedData(data, signature), certificate)) {
            throw new IllegalStateException(keyFile + " is not the private key of " + certificateFile);
        }
        return signature;
    }

    private boolean isValid(CMSSignedData signedData, X509CertificateHolder certificate)
            throws OperatorCreationException, GeneralSecurityException {
        try {
            var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
            return signedData.verifySignatures(signerId -> verifier);
        } catch (CMSException e) {
            return false;
        } catch (java.security.cert.CertificateException e) {
            throw new GeneralSecurityException(e);
        }
    }

    PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encryptedKey.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (Exception e) { // of various types, as a wrong password may decrypt to garbage
            throw new IllegalStateException("Cannot decrypt " + keyFile
                    + ": the password, given by the environment variable SIGNING_PASSWORD, is wrong", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't start with a PEM " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
