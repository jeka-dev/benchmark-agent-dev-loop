import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes, next to the jar, the list of the libraries it embeds ('libraries.json') and its signature. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibraryListSigner {

    private static final String PASSWORD_VARIABLE = "SIGNING_PASSWORD";

    private static final String DEFAULT_PASSWORD = "library-demo";

    // Where Spring Boot puts the libraries in a bootable jar
    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    record Library(String file, String sha256) {
    }

    static void sign(Path jar, Path signingDir) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // So that a failure does not leave the list of a previous jar
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            List<Library> libraries = libraries(jar);
            byte[] content = JsonMapper.shared().writeValueAsBytes(libraries);
            byte[] signed = signature(content, signingDir);
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("List of %s libraries signed.", libraries.size());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private static List<Library> libraries(Path jar) throws Exception {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<Library> result = new java.util.ArrayList<>();
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARY_DIR)) {
                    continue;
                }
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream content = zip.getInputStream(entry)) {
                    digest.update(content.readAllBytes());
                }
                result.add(new Library(entry.getName().substring(LIBRARY_DIR.length()),
                        HexFormat.of().formatHex(digest.digest())));
            }
            if (result.isEmpty()) {
                throw new IllegalStateException("No library found in " + jar);
            }
            result.sort(java.util.Comparator.comparing(Library::file));
            return result;
        }
    }

    /** Detached CMS signature, DER encoded. */
    private static byte[] signature(byte[] content, Path signingDir) throws Exception {
        Provider provider = new BouncyCastleProvider();
        X509CertificateHolder certificate = (X509CertificateHolder) readPem(signingDir.resolve("certificate.pem"));
        PrivateKey key = privateKey(signingDir.resolve("key.pem"), provider);

        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] result = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

        // Fails if the key is not the one of the certificate
        CMSSignedData signed = new CMSSignedData(new CMSProcessableByteArray(content), result);
        for (SignerInformation information : signed.getSignerInfos().getSigners()) {
            if (!information.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider)
                    .build(certificate))) {
                throw new IllegalStateException("The signature does not match the certificate");
            }
        }
        return result;
    }

    private static PrivateKey privateKey(Path file, Provider provider) throws Exception {
        String password = System.getenv().getOrDefault(PASSWORD_VARIABLE, DEFAULT_PASSWORD);
        PKCS8EncryptedPrivateKeyInfo encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo decrypted;
        try {
            decrypted = encrypted.decryptPrivateKeyInfo(new JcePKCSPBEInputDecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decrypt " + file + ": wrong password? It is read from the "
                    + PASSWORD_VARIABLE + " environment variable.", e);
        }
        return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(decrypted);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }
}
