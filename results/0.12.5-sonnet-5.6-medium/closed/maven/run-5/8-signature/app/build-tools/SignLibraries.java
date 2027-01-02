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

import org.bouncycastle.asn1.ASN1Encoding;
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
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

/**
 * Build task, run by Maven (see pom.xml): lists the libraries embedded in the runnable jar in
 * libraries.json, next to the jar, and signs that list in libraries.json.p7s.
 *
 * <p>Arguments: runnable jar, private key, certificate. The password of the key is read from the
 * environment variable SIGNING_PASSWORD, so that it never appears on a command line.
 */
public class SignLibraries {

    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");

        // Remove earlier output first, so that a failed run leaves no list or signature of an older jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        PrivateKey key = readKey(Path.of(args[1]));
        X509Certificate certificate = readCertificate(Path.of(args[2]));

        byte[] content = listLibraries(jar);
        byte[] signed = sign(content, key, certificate);
        verify(content, signed, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
        System.out.println("Signed " + list);
    }

    private static byte[] listLibraries(Path jar) throws Exception {
        var hashes = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar.toFile())) {
            for (var entry : zip.stream().toList()) {
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar")) {
                    try (var in = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        hashes.put(name.substring(name.lastIndexOf('/') + 1), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            fail("No library found in " + jar + ": is it the runnable jar?");
        }
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"" + e.getKey() + "\", \"sha256\": \"" + e.getValue() + "\"}")
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"))
                .getBytes(StandardCharsets.UTF_8);
    }

    private static PrivateKey readKey(Path file) throws IOException {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            fail(file + " is not an encrypted PKCS#8 private key");
            return null;
        }
        try {
            var decryptor = new JcePKCSPBEInputDecryptorProviderBuilder().setProvider(PROVIDER)
                    .build(password.toCharArray());
            return new JcaPEMKeyConverter().setProvider(PROVIDER)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (PKCSException | IOException e) {
            fail("Cannot decrypt " + file + ": wrong password? Check the SIGNING_PASSWORD environment variable.");
            return null;
        }
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        if (!(readPem(file) instanceof X509CertificateHolder holder)) {
            fail(file + " is not a certificate");
            return null;
        }
        return new JcaX509CertificateConverter().setProvider(PROVIDER).getCertificate(holder);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); var parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build();
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        // false: the signature is detached, the content stays in its own file.
        return generator.generate(new CMSProcessableByteArray(content), false).getEncoded(ASN1Encoding.DER);
    }

    /** Catches a private key that does not belong to the certificate. */
    private static void verify(byte[] content, byte[] signed, X509Certificate certificate) throws Exception {
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate);
        for (SignerInformation signer : new CMSSignedData(new CMSProcessableByteArray(content), signed)
                .getSignerInfos().getSigners()) {
            if (!signer.verify(verifier)) {
                fail("The signature does not verify: do the key and the certificate belong together?");
            }
        }
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
