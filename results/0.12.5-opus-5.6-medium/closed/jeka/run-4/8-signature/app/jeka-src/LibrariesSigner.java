import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import org.bouncycastle.operator.OperatorException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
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
import java.security.cert.CertificateException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in the bootable jar, and its detached signature, beside this jar. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";
    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";

    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;

    record Library(String file, String sha256) {
    }

    LibrariesSigner(Path signingDir) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
    }

    void sign(Path jar) {
        JkPathFile listFile = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signatureFile = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // On failure, leave no list nor signature of a previous jar
        listFile.deleteIfExists();
        signatureFile.deleteIfExists();
        try {
            List<Library> libraries = librariesOf(jar);
            byte[] list = JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
            byte[] signature = signatureOf(list);
            listFile.write(list);
            signatureFile.write(signature);
            JkLog.info("%s libraries listed in %s, signed in %s.",
                    libraries.size(), listFile.get().getFileName(), signatureFile.get().getFileName());
        } catch (IOException | GeneralSecurityException | OperatorException | CMSException e) {
            throw new IllegalStateException("Cannot sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    private static List<Library> librariesOf(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES_DIR) && !entry.isDirectory()) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.add(new Library(entry.getName().substring(LIBRARIES_DIR.length()),
                                HexFormat.of().formatHex(hash)));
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
            throws IOException, GeneralSecurityException, OperatorException, CMSException {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(readKey());
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()).build(signer, certificate));
        generator.addCertificate(certificate);
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false); // false: detached

        // Fails if the key is not the one of the certificate
        SignerInformation signerInfo = signed.getSignerInfos().getSigners().iterator().next();
        try {
            if (!signerInfo.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
                throw new IllegalStateException("The signature is not valid");
            }
        } catch (CMSException | CertificateException e) {
            throw new IllegalStateException(keyFile + " doesn't match " + certificateFile + ": " + e.getMessage(), e);
        }
        return signed.getEncoded(ASN1Encoding.DER);
    }

    private PrivateKey readKey() throws IOException, OperatorException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        String variable = System.getenv(PASSWORD_VARIABLE);
        char[] password = (variable == null ? DEFAULT_PASSWORD : variable).toCharArray();
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (PKCSException | IOException e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile + ": wrong password? It is read from the "
                    + "environment variable " + PASSWORD_VARIABLE, e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't hold the expected PEM object " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
