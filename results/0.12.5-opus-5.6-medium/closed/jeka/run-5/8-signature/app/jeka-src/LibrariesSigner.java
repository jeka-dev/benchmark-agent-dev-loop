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
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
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

/** Writes next to the jar the list of the libraries it embeds, and the signature of this list. */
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
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // If this fails, don't leave the files of a previous jar
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            byte[] content = JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(librariesOf(jar));
            byte[] signed = sign(content);
            Files.write(list, content);
            Files.write(signature, signed);
        } catch (IOException | GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    private static List<Library> librariesOf(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : (Iterable<ZipEntry>) zip.stream().map(ZipEntry.class::cast)::iterator) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARIES_DIR)) {
                    continue;
                }
                try (InputStream library = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                    libraries.add(new Library(entry.getName().substring(LIBRARIES_DIR.length()),
                            HexFormat.of().formatHex(hash)));
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    /** Returns a detached CMS signature, in DER. */
    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(readKey()), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");
        verify(content, signature, certificate);
        return signature;
    }

    /** Detects a certificate which is not the one of the key. */
    private void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException {
        CMSSignedData signedData = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        for (SignerInformation signer : signedData.getSignerInfos()) {
            boolean valid;
            try {
                valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate));
            } catch (CertificateException e) {
                throw new IllegalStateException("Invalid certificate " + certificateFile + ": " + e.getMessage(), e);
            }
            if (!valid) {
                throw new IllegalStateException(certificateFile + " is not the certificate of " + keyFile);
            }
        }
    }

    private PrivateKey readKey() throws IOException, OperatorCreationException {
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        PKCS8EncryptedPrivateKeyInfo encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encryptedKey.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider).build(password.toCharArray()));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (PKCSException | IOException e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile + ": wrong password? It is the value of the "
                    + "environment variable " + PASSWORD_VARIABLE + ", or the default one when it is not set", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " does not hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
