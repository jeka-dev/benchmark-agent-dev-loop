import dev.jeka.core.api.file.JkPathFile;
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
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in a bootable jar next to it, with its detached CMS signature. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibraryListSigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    private static final String ALGORITHM = "SHA256withRSA";

    private static final Provider BOUNCY_CASTLE = new BouncyCastleProvider();

    static void sign(Path jar, Path keyFile, Path certificateFile, String password) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // So that a failure doesn't leave the files of a previous build next to the new jar
        JkPathFile.of(list).deleteIfExists();
        JkPathFile.of(signature).deleteIfExists();
        try {
            byte[] content = libraries(jar);
            byte[] signed = signature(content, privateKey(keyFile, password), certificate(certificateFile));
            JkPathFile.of(list).write(content);
            JkPathFile.of(signature).write(signed);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
        JkLog.info("Signed list of libraries written in %s", list);
    }

    private static byte[] libraries(Path jar) throws Exception {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (entry.isDirectory() || !entry.getName().startsWith(LIBRARY_DIR)) {
                    continue;
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    hashes.put(entry.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(hash));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar + ": is it a bootable jar?");
        }
        List<Library> libraries = hashes.entrySet().stream()
                .map(entry -> new Library(entry.getKey(), entry.getValue()))
                .toList();
        return JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries);
    }

    private static PrivateKey privateKey(Path keyFile, String password) throws Exception {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        PrivateKeyInfo decrypted;
        try {
            decrypted = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(BOUNCY_CASTLE)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile
                    + ": wrong password? It is read from the SIGNING_PASSWORD environment variable.", e);
        }
        return new JcaPEMKeyConverter().setProvider(BOUNCY_CASTLE).getPrivateKey(decrypted);
    }

    private static X509CertificateHolder certificate(Path file) throws IOException {
        return readPem(file, X509CertificateHolder.class);
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(file))) {
            Object object = parser.readObject();
            if (!type.isInstance(object)) {
                throw new IllegalStateException("No " + type.getSimpleName() + " found in " + file);
            }
            return type.cast(object);
        }
    }

    private static byte[] signature(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        var signerInfo = new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BOUNCY_CASTLE).build())
                .build(new JcaContentSignerBuilder(ALGORITHM).setProvider(BOUNCY_CASTLE).build(key), certificate);
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(signerInfo);
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        var data = new CMSProcessableByteArray(content);
        byte[] signed = generator.generate(data, false).getEncoded("DER");

        // Fails the build if the key is not the one of the certificate, or if the certificate is not valid today
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(BOUNCY_CASTLE).build(certificate);
        for (SignerInformation signer : new CMSSignedData(data, signed).getSignerInfos()) {
            if (!signer.verify(verifier)) {
                throw new IllegalStateException("The private key doesn't match the certificate");
            }
        }
        return signed;
    }

    private record Library(String file, String sha256) {
    }
}
