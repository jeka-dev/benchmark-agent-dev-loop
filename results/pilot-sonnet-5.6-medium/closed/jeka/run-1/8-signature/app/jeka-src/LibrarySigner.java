import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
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
import org.bouncycastle.pkcs.PKCSException;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in the runnable jar, and signs it. */
class LibrarySigner {

    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    static void sign(Path jar, Path signingDir) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // So that a failure can't leave the files of a previous jar
        JkPathFile.of(list).deleteIfExists();
        JkPathFile.of(signature).deleteIfExists();

        Map<String, String> libraries = hashLibraries(jar);
        byte[] content = libraries.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"))
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] signed = cmsSignature(content, signingDir);
        JkPathFile.of(list).write(content);
        JkPathFile.of(signature).write(signed);
        JkLog.info("%s libraries listed and signed.", libraries.size());
    }

    /** SHA-256 of each library of the jar, sorted by file name. */
    private static Map<String, String> hashLibraries(Path jar) {
        var libraries = new TreeMap<String, String>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> entries = zip.stream()
                    .filter(entry -> entry.getName().startsWith("BOOT-INF/lib/") && entry.getName().endsWith(".jar"))
                    .toList();
            for (ZipEntry entry : entries) {
                String name = entry.getName().substring("BOOT-INF/lib/".length());
                // Maven file names need no JSON escaping
                if (!name.matches("[A-Za-z0-9._+-]+")) {
                    throw new IllegalStateException("Unexpected library name: " + name);
                }
                try (InputStream library = zip.getInputStream(entry)) {
                    var digest = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                    libraries.put(name, HexFormat.of().formatHex(digest));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        return libraries;
    }

    /** Detached CMS signature in DER, including the certificate. */
    private static byte[] cmsSignature(byte[] content, Path signingDir) {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        X509CertificateHolder certificate = (X509CertificateHolder) readPem(signingDir.resolve("certificate.pem"));
        PrivateKey key = decrypt((PKCS8EncryptedPrivateKeyInfo) readPem(signingDir.resolve("key.pem")), password);
        try {
            var generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                    new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build())
                    .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key), certificate));
            generator.addCertificates(new JcaCertStore(List.of(certificate)));
            byte[] signature = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

            // Fails if the key is not the one of the certificate
            var signer = new CMSSignedData(new CMSProcessableByteArray(content), signature)
                    .getSignerInfos().getSigners().iterator().next();
            if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate))) {
                throw new IllegalStateException("The signature does not match certificate.pem");
            }
            return signature;
        } catch (CMSException | OperatorCreationException | CertificateException | IOException e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private static PrivateKey decrypt(PKCS8EncryptedPrivateKeyInfo encrypted, String password) {
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(PROVIDER)
                    .build(password.toCharArray());
            return new JcaPEMKeyConverter().setProvider(PROVIDER)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (OperatorCreationException | PKCSException | IOException e) {
            throw new IllegalStateException(
                    "Cannot decrypt the signing key: wrong password? Set SIGNING_PASSWORD.", e);
        }
    }

    private static Object readPem(Path file) {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
