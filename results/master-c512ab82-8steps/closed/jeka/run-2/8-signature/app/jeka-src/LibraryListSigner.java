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

/** Writes the list of the libraries embedded in a bootable jar, and its detached CMS signature, next to this jar. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibraryListSigner {

    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider bouncyCastle = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;

    private record Library(String file, String sha256) {
    }

    LibraryListSigner(Path signingDir) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
    }

    void writeSignedList(Path jar) {
        Path listFile = jar.resolveSibling("libraries.json");
        Path signatureFile = jar.resolveSibling("libraries.json.p7s");
        try {
            // If something fails, don't leave the files of a previous jar next to the new one
            Files.deleteIfExists(listFile);
            Files.deleteIfExists(signatureFile);

            PrivateKey key = readKey();
            X509CertificateHolder certificate = readCertificate();
            List<Library> libraries = listLibraries(jar);
            byte[] list = JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
            byte[] signature = sign(list, key, certificate);
            verify(list, signature, certificate);

            Files.write(listFile, list);
            Files.write(signatureFile, signature);
            JkLog.info("%s libraries listed in %s, signed by %s.", libraries.size(), listFile.getFileName(),
                    certificate.getSubject());
        } catch (IOException | GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    private static List<Library> listLibraries(Path jar) throws IOException, GeneralSecurityException {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES_DIR) && entry.getName().endsWith(".jar")) {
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

    private PrivateKey readKey() throws IOException, OperatorCreationException {
        String password = System.getenv(PASSWORD_VARIABLE);
        if (password == null) {
            password = DEFAULT_PASSWORD;
        }
        var encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(bouncyCastle)
                .build(password.toCharArray());
        try {
            return new JcaPEMKeyConverter().setProvider(bouncyCastle)
                    .getPrivateKey(encryptedKey.decryptPrivateKeyInfo(decryptor));
        } catch (PKCSException | IOException e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile + ": wrong password? It is the value of the "
                    + "environment variable " + PASSWORD_VARIABLE + ", or a default one when it is not set", e);
        }
    }

    private X509CertificateHolder readCertificate() throws IOException {
        return readPem(certificateFile, X509CertificateHolder.class);
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't contain a " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }

    private byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException, IOException {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder().setProvider(bouncyCastle)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        boolean encapsulate = false; // detached signature
        return generator.generate(new CMSProcessableByteArray(content), encapsulate).getEncoded(ASN1Encoding.DER);
    }

    /** Fails if the certificate is not the one of the key, or is not valid now. */
    private void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws CMSException, OperatorCreationException, GeneralSecurityException {
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(bouncyCastle).build(certificate);
        CMSSignedData signedData = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        for (SignerInformation signer : signedData.getSignerInfos()) {
            if (!signer.verify(verifier)) {
                throw new IllegalStateException(keyFile + " is not the key of " + certificateFile);
            }
        }
    }
}
