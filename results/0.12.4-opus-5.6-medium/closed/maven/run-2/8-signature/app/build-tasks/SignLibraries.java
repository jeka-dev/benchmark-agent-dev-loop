import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.cert.X509CertificateHolder;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven once the runnable jar is created (see pom.xml): lists the libraries embedded in the jar
 * in libraries.json, next to it, and signs this list in libraries.json.p7s. Arguments: jar, private key, certificate.
 */
public class SignLibraries {

    private static final String LIBRARIES = "BOOT-INF/lib/";
    private static final String DEFAULT_PASSWORD = "library-demo";
    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    private record Library(String file, String sha256) {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // A failed build must not leave the files of a previous one next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);
        try {
            byte[] content = JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries(jar));
            byte[] signed = sign(content, readKey(Path.of(args[1])), readCertificate(Path.of(args[2])));
            Files.write(list, content);
            Files.write(signature, signed);
        } catch (SigningException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static List<Library> libraries(Path jar) throws Exception {
        List<Library> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.getName().startsWith(LIBRARIES) && entry.getName().endsWith(".jar")) {
                    try (InputStream library = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                        libraries.add(new Library(
                                entry.getName().substring(LIBRARIES.length()), HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new SigningException("No library in " + jar + ": is it the runnable jar?");
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    private static PrivateKey readKey(Path file) throws IOException {
        if (!(readPem(file) instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
            throw new SigningException(file + " is not an encrypted PKCS#8 private key");
        }
        String variable = System.getenv("SIGNING_PASSWORD");
        char[] password = (variable == null ? DEFAULT_PASSWORD : variable).toCharArray();
        try {
            return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(PROVIDER).build(password)));
        } catch (PKCSException | IOException | RuntimeException | org.bouncycastle.operator.OperatorCreationException e) {
            throw new SigningException("Cannot decrypt " + file + ": wrong password? It is "
                    + (variable == null ? "the default one, as SIGNING_PASSWORD is not set" : "taken from SIGNING_PASSWORD")
                    + " (" + e.getMessage() + ")");
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws IOException {
        if (readPem(file) instanceof X509CertificateHolder certificate) {
            return certificate;
        }
        throw new SigningException(file + " is not a certificate");
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    /** Returns a detached CMS signature, in DER, after checking it against the certificate. */
    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder()
                .setProvider(PROVIDER)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificate(certificate);
        CMSProcessableByteArray data = new CMSProcessableByteArray(content);
        byte[] signature = generator.generate(data, false).getEncoded(ASN1Encoding.DER);

        SignerInformation signer = new CMSSignedData(data, signature).getSignerInfos().iterator().next();
        boolean valid;
        try {
            valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate));
        } catch (CMSException e) {
            throw new SigningException("The signature cannot be verified with the certificate: " + e.getMessage());
        }
        if (!valid) {
            throw new SigningException("The private key is not the one of the certificate");
        }
        return signature;
    }

    private static class SigningException extends RuntimeException {

        SigningException(String message) {
            super(message);
        }
    }
}
