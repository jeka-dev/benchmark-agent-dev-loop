import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.pkcs.jcajce.JcePKCSPBEInputDecryptorProviderBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the signed list of the libraries embedded in the runnable jar, next to it. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibraryList {

    private static final Provider BC = new BouncyCastleProvider();

    static void writeAndSign(Path jar, Path signingDir) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // A failure must not leave the files of a previous jar next to the new one
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);
            byte[] content = describeLibraries(jar).getBytes(StandardCharsets.UTF_8);
            byte[] signed = sign(content, signingDir);
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("Signed list of libraries written to %s", list);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** Reads the jar itself, so that the list tells exactly what is delivered. */
    private static String describeLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> e.getName().matches("BOOT-INF/lib/.+\\.jar")).toList()) {
                String name = entry.getName().substring("BOOT-INF/lib/".length());
                // Names are written in JSON as they are
                if (!name.matches("[A-Za-z0-9._+-]+")) {
                    throw new IllegalStateException("Unexpected library file name: " + name);
                }
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    hashes.put(name, HexFormat.of().formatHex(digest));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        return hashes.entrySet().stream()
                .map(e -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(e.getKey(), e.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static byte[] sign(byte[] content, Path signingDir)
            throws IOException, GeneralSecurityException, OperatorCreationException, CMSException {
        X509CertificateHolder certificate = readPem(signingDir.resolve("certificate.pem"), X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC)
                .build(readKey(signingDir.resolve("key.pem")));

        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false) // false: detached
                .getEncoded("DER");

        verify(content, signature, certificate);
        return signature;
    }

    /** Catches, among others, a key which is not the one of the certificate. */
    private static void verify(byte[] content, byte[] signature, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException {
        CMSSignedData signed = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate);
        for (SignerInformation signer : signed.getSignerInfos()) {
            if (!signer.verify(verifier)) {
                throw new IllegalStateException("The signature does not match the certificate");
            }
        }
    }

    private static PrivateKey readKey(Path keyFile) throws IOException, GeneralSecurityException, OperatorCreationException {
        String password = System.getenv("SIGNING_PASSWORD");
        if (password == null) {
            password = "library-demo";
        }
        var encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        PrivateKeyInfo key;
        try {
            key = encrypted.decryptPrivateKeyInfo(
                    new JcePKCSPBEInputDecryptorProviderBuilder().setProvider(BC).build(password.toCharArray()));
        } catch (PKCSException e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile
                    + ": wrong password? It is read from SIGNING_PASSWORD.", e);
        }
        return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(key);
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IllegalStateException(file + " does not hold a " + type.getSimpleName());
            }
            return type.cast(object);
        }
    }
}
