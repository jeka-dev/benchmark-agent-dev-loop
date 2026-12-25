import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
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

/**
 * Build step, run by Maven (see pom.xml): lists the libraries embedded in the runnable jar in
 * libraries.json and writes its detached CMS signature to libraries.json.p7s.
 *
 * <p>Arguments: jar, private key, certificate. The key's password is read from the environment
 * variable SIGNING_PASSWORD, so that it does not show in the process list.
 */
public class SignLibraries {

    private static final String LIBRARY_DIRECTORY = "BOOT-INF/lib/";

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // Remove earlier output first, so that a failed run leaves no list of another jar behind.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        String password = System.getenv("SIGNING_PASSWORD");
        PrivateKey key = readKey(Path.of(args[1]), password != null ? password : "library-demo");
        X509CertificateHolder certificate = readCertificate(Path.of(args[2]));

        byte[] json = listLibraries(jar).getBytes(StandardCharsets.UTF_8);
        byte[] signed = sign(json, key, certificate);

        Files.write(list, json);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static PrivateKey readKey(Path file, String password) throws IOException, OperatorCreationException {
        try (var parser = new PEMParser(new FileReader(file.toFile(), StandardCharsets.US_ASCII))) {
            if (!(parser.readObject() instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
                throw fail(file + " is not an encrypted PKCS#8 private key");
            }
            PrivateKeyInfo info = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(new BouncyCastleProvider())
                    .build(password.toCharArray()));
            return new JcaPEMKeyConverter().getPrivateKey(info);
        } catch (PKCSException | IOException e) {
            // A wrong password shows up as a padding or decoding error.
            throw fail("Cannot decrypt " + file + ": wrong password (see SIGNING_PASSWORD) or damaged key");
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws IOException {
        try (var parser = new PEMParser(new FileReader(file.toFile(), StandardCharsets.US_ASCII))) {
            if (!(parser.readObject() instanceof X509CertificateHolder certificate)) {
                throw fail(file + " is not a certificate");
            }
            return certificate;
        }
    }

    private static String listLibraries(Path jar) throws IOException, NoSuchAlgorithmException {
        var hashes = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar.toFile())) {
            List<String> entries = zip.stream()
                    .map(entry -> entry.getName())
                    .filter(name -> name.startsWith(LIBRARY_DIRECTORY) && name.endsWith(".jar"))
                    .toList();
            for (String entry : entries) {
                try (var in = zip.getInputStream(zip.getEntry(entry))) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    hashes.put(entry.substring(LIBRARY_DIRECTORY.length()), HexFormat.of().formatHex(hash));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw fail("No libraries in " + jar + ": is it the runnable jar?");
        }
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": " + quote(e.getKey()) + ", \"sha256\": \"" + e.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static String quote(String text) {
        return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws Exception {
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(
                new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                        .build(new JcaContentSignerBuilder("SHA256withRSA").build(key), certificate));
        generator.addCertificate(certificate);
        byte[] der = generator.generate(new CMSProcessableByteArray(content), false)
                .getEncoded(ASN1Encoding.DER);
        verify(content, der, certificate);
        return der;
    }

    /** Catches a key that does not belong to the certificate, which signing alone would not. */
    private static void verify(byte[] content, byte[] der, X509CertificateHolder certificate) throws Exception {
        X509Certificate x509 = new JcaX509CertificateConverter().getCertificate(certificate);
        var signed = new CMSSignedData(new CMSProcessableByteArray(content), der);
        SignerInformation signer = signed.getSignerInfos().getSigners().iterator().next();
        boolean valid;
        try {
            valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().build(x509));
        } catch (CMSException e) {
            valid = false;
        }
        if (!valid) {
            throw fail("The private key does not match the certificate");
        }
    }

    /** Ends the build step with a message rather than a stack trace. */
    private static IllegalStateException fail(String message) {
        System.err.println(message);
        System.exit(1);
        return new IllegalStateException(message);
    }
}
