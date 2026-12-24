import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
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
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

/**
 * Build step, run by Maven (see pom.xml) after the runnable jar is created: lists the libraries
 * embedded in it in libraries.json and signs that list into libraries.json.p7s. Any failure exits
 * non-zero, which fails the build.
 *
 * <p>Arguments: jar, encrypted private key, certificate. The password of the key is read from
 * SIGNING_PASSWORD, so that it does not appear on a command line.
 */
public class SignLibraries {

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // A failed build must not leave the list or signature of an earlier one next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        String password = System.getenv("SIGNING_PASSWORD");
        PrivateKey key = readKey(Path.of(args[1]), password != null ? password : "library-demo");
        X509CertificateHolder certificate = readPem(Path.of(args[2]), X509CertificateHolder.class);

        byte[] content = describeLibraries(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(content, key, certificate);
        // Fails, among other things, if the key does not belong to the certificate.
        verify(content, signed, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.US_ASCII);
                var parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IOException(file + " does not contain the expected " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }

    private static PrivateKey readKey(Path file, String password) throws Exception {
        var encrypted = readPem(file, PKCS8EncryptedPrivateKeyInfo.class);
        var provider = new BouncyCastleProvider();
        PrivateKeyInfo decrypted;
        try {
            decrypted = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            throw new IOException("Cannot decrypt " + file + ": wrong password? Check SIGNING_PASSWORD.", e);
        }
        return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(decrypted);
    }

    private static String describeLibraries(Path jar) throws Exception {
        var hashes = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar.toFile())) {
            for (var entry : zip.stream().toList()) {
                String path = entry.getName();
                if (entry.isDirectory() || !path.startsWith("BOOT-INF/lib/") || !path.endsWith(".jar")) {
                    continue;
                }
                try (var in = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    hashes.put(path.substring("BOOT-INF/lib/".length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IOException("No embedded library found in " + jar + ": is it the runnable jar?");
        }
        // Maven file names contain no character that would need escaping in JSON.
        return hashes.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}"
                        .formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws Exception {
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(
                new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                        .build(new JcaContentSignerBuilder("SHA256withRSA").build(key), certificate));
        X509Certificate x509 = new JcaX509CertificateConverter().getCertificate(certificate);
        generator.addCertificates(new JcaCertStore(List.of(x509)));
        // false: detached, the signature does not contain the signed file.
        return generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");
    }

    private static void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws Exception {
        var signed = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().build(certificate);
        for (SignerInformation signer : signed.getSignerInfos().getSigners()) {
            if (!signer.verify(verifier)) {
                throw new IOException("The signature does not verify with the certificate");
            }
        }
    }
}
