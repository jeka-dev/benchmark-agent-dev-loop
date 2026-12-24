import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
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
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build tool, not part of the application: lists the libraries embedded in the runnable jar, and
 * signs this list. Run by the "sign-libraries" execution in pom.xml.
 *
 * <p>Arguments: runnable jar, private key, certificate. Writes libraries.json and
 * libraries.json.p7s next to the jar. The environment variable SIGNING_PASSWORD holds the password
 * of the key.
 */
public class LibrariesSigner {

    private static final String LIBRARIES_DIRECTORY = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path keyFile = Path.of(args[1]);
        Path certificateFile = Path.of(args[2]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // If anything fails, no signature of a previous build must remain.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);
        try {
            PrivateKey key = readKey(keyFile);
            X509Certificate certificate = readCertificate(certificateFile);
            byte[] json = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build()
                    .writeValueAsBytes(listLibraries(jar));
            byte[] signed = sign(json, key, certificate);
            Files.write(list, json);
            Files.write(signature, signed);
        } catch (SigningException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static List<Library> listLibraries(Path jar) throws Exception {
        Map<String, Library> libraries = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES_DIRECTORY) && !entry.isDirectory()) {
                    String file = entry.getName().substring(LIBRARIES_DIRECTORY.length());
                    try (InputStream in = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        libraries.put(file, new Library(file, HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new SigningException("No library in " + jar + ": is it the runnable jar?");
        }
        return List.copyOf(libraries.values());
    }

    private static PrivateKey readKey(Path file) throws Exception {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new SigningException(file + " is not an encrypted PKCS#8 private key");
        }
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", DEFAULT_PASSWORD);
        try {
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(PROVIDER)
                    .build(password.toCharArray());
            return new JcaPEMKeyConverter()
                    .setProvider(PROVIDER)
                    .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
        } catch (IOException | PKCSException e) {
            throw new SigningException("Cannot decrypt " + file
                    + ": wrong password, check the environment variable SIGNING_PASSWORD (" + e.getMessage() + ")");
        }
    }

    private static X509Certificate readCertificate(Path file) throws Exception {
        if (!(readPem(file) instanceof X509CertificateHolder certificate)) {
            throw new SigningException(file + " is not a certificate");
        }
        return new JcaX509CertificateConverter().setProvider(PROVIDER).getCertificate(certificate);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509Certificate certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder()
                .setProvider(PROVIDER)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSProcessableByteArray data = new CMSProcessableByteArray(content);
        boolean encapsulate = false; // detached: the signature does not contain the data
        byte[] der = generator.generate(data, encapsulate).toASN1Structure().getEncoded(ASN1Encoding.DER);

        // Catches a certificate which is not that of the key.
        SignerInformation signer = new CMSSignedData(data, der).getSignerInfos().iterator().next();
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate.getPublicKey());
        boolean valid;
        try {
            valid = signer.verify(verifier);
        } catch (CMSException e) {
            valid = false;
        }
        if (!valid) {
            throw new SigningException("The private key does not match the certificate");
        }
        return der;
    }

    private static class SigningException extends Exception {

        SigningException(String message) {
            super(message);
        }
    }
}
