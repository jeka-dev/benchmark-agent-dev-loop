import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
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
import org.bouncycastle.operator.InputDecryptorProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

/** Lists the libraries embedded in a Spring Boot jar, and signs this list. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrarySigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    private static final Provider PROVIDER = new BouncyCastleProvider();

    static void sign(Path jar, Path keyFile, Path certificateFile, char[] password) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // A failure must not leave the files of a previous build next to the new jar
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            byte[] content = listLibraries(jar).getBytes(StandardCharsets.UTF_8);
            PrivateKey key = readKey(keyFile, password);
            byte[] signed = signDetached(content, key, readCertificate(certificateFile));

            Files.write(list, content);
            Files.write(signature, signed);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
        JkLog.info("Signed list of libraries created: %s", list);
    }

    /** Reads the libraries from the jar itself, so that the list is exactly what is delivered. */
    private static String listLibraries(Path jar) throws Exception {
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            List<String> names = jarFile.stream()
                    .filter(entry -> !entry.isDirectory() && entry.getName().startsWith(LIBRARY_DIR))
                    .map(entry -> entry.getName().substring(LIBRARY_DIR.length()))
                    .sorted()
                    .toList();
            if (names.isEmpty()) {
                throw new IllegalStateException("No library found in " + jar);
            }
            return names.stream()
                    .map(name -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(name, sha256(jarFile, name)))
                    .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
        }
    }

    private static String sha256(JarFile jarFile, String name) {
        try (InputStream in = jarFile.getInputStream(jarFile.getEntry(LIBRARY_DIR + name))) {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read " + name, e);
        }
    }

    private static PrivateKey readKey(Path keyFile, char[] password) throws Exception {
        PKCS8EncryptedPrivateKeyInfo encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(keyFile);
        InputDecryptorProvider decryptor = new JcePKCSPBEInputDecryptorProviderBuilder()
                .setProvider(PROVIDER)
                .build(password);
        PrivateKeyInfo keyInfo;
        try {
            keyInfo = encrypted.decryptPrivateKeyInfo(decryptor);
        } catch (Exception e) {
            throw new IllegalStateException("cannot decrypt " + keyFile + ", check SIGNING_PASSWORD", e);
        }
        return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(keyInfo);
    }

    private static X509CertificateHolder readCertificate(Path certificateFile) throws IOException {
        return (X509CertificateHolder) readPem(certificateFile);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] signDetached(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws Exception {
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build())
                .build(signer, certificate));
        generator.addCertificate(certificate);
        byte[] encoded = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

        // Fails if the key does not match the certificate, or if the certificate is not valid today
        CMSSignedData signed = new CMSSignedData(new CMSProcessableByteArray(content), encoded);
        for (SignerInformation information : signed.getSignerInfos()) {
            if (!information.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER)
                    .build(certificate))) {
                throw new IllegalStateException("the signature cannot be verified with the certificate");
            }
        }
        return encoded;
    }
}
