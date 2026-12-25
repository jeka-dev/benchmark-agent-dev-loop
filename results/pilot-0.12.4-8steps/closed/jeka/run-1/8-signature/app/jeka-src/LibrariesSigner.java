import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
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

/**
 * Writes the list of the libraries embedded in the runnable jar, and its signature, next to this jar.
 * Jackson comes with the dependencies of {@link GenreGenerator}.
 */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87") // not in the jar of the application
class LibrariesSigner {

    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";

    /** Where Spring Boot puts the libraries in the jar. */
    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider bouncyCastle = new BouncyCastleProvider();

    private final Path keyFile;
    private final Path certificateFile;

    LibrariesSigner(Path signingDir) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
    }

    void writeSignedList(Path jar) {
        Path listFile = jar.resolveSibling("libraries.json");
        Path signatureFile = jar.resolveSibling("libraries.json.p7s");
        try {
            // If this build fails, don't leave the files of the previous one next to the new jar
            Files.deleteIfExists(listFile);
            Files.deleteIfExists(signatureFile);

            List<Library> libraries = librariesOf(jar);
            byte[] list = JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
            byte[] signature = sign(list);
            JkPathFile.of(listFile).write(list);
            JkPathFile.of(signatureFile).write(signature);
            JkLog.info("%s embedded libraries listed and signed in %s", libraries.size(), listFile.getFileName());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Can't sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private static List<Library> librariesOf(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARIES_DIR)) {
                    continue;
                }
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    libraries.add(new Library(
                            entry.getName().substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(hash)));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    /** Returns a detached CMS signature, in DER format. */
    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA")
                .setProvider(bouncyCastle).build(readPrivateKey());
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(bouncyCastle).build())
                .build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);

        // Fails when the certificate is expired, or is not the one of the key
        SignerInformation signature = signedData.getSignerInfos().iterator().next();
        if (!signature.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(bouncyCastle).build(certificate))) {
            throw new IllegalStateException(certificateFile + " is not the certificate of " + keyFile);
        }
        return signedData.toASN1Structure().getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readPrivateKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        String variable = System.getenv(PASSWORD_VARIABLE);
        char[] password = (variable != null ? variable : DEFAULT_PASSWORD).toCharArray();
        try {
            return new JcaPEMKeyConverter().setProvider(bouncyCastle).getPrivateKey(
                    encryptedKey.decryptPrivateKeyInfo(
                            new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(bouncyCastle).build(password)));
        } catch (PKCSException | PEMException | OperatorCreationException e) {
            throw new IllegalStateException("Can't decrypt " + keyFile + ": wrong password? It is the value of the "
                    + PASSWORD_VARIABLE + " environment variable" + (variable == null ? ", which is not set" : ""), e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't contain the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }

    record Library(String file, String sha256) {
    }
}
