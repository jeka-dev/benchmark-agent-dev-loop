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
import java.io.Reader;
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

/** Writes next to the jar the signed list of the libraries it embeds. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibrariesSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider provider = new BouncyCastleProvider();

    void sign(Path jar, Path keyFile, Path certificateFile, String password) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // A failed signing must not leave the files of a previous jar beside the new one
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);
            byte[] content = libraries(jar);
            byte[] cms = cms(content, privateKey(keyFile, password), certificate(certificateFile));
            Files.write(list, content);
            Files.write(signature, cms);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
        JkLog.info("List of libraries signed in " + signature.getFileName());
    }

    private byte[] libraries(Path jar) throws Exception {
        Map<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName();
                if (!name.startsWith(LIBRARIES_DIR) || !name.endsWith(".jar")) {
                    continue;
                }
                try (InputStream library = zip.getInputStream(entry)) {
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(library.readAllBytes());
                    hashes.put(name.substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(hash));
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        List<Library> libraries = hashes.entrySet().stream()
                .map(e -> new Library(e.getKey(), e.getValue()))
                .toList();
        return JsonMapper.shared().writeValueAsBytes(libraries);
    }

    record Library(String file, String sha256) {
    }

    private PrivateKey privateKey(Path keyFile, String password) throws Exception {
        PKCS8EncryptedPrivateKeyInfo encrypted = (PKCS8EncryptedPrivateKeyInfo) pem(keyFile);
        PrivateKeyInfo keyInfo;
        try {
            keyInfo = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decrypt " + keyFile.getFileName()
                    + ": wrong password? It is read from the SIGNING_PASSWORD environment variable.", e);
        }
        return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(keyInfo);
    }

    private X509CertificateHolder certificate(Path certificateFile) throws IOException {
        return (X509CertificateHolder) pem(certificateFile);
    }

    private static Object pem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private byte[] cms(byte[] content, PrivateKey key, X509CertificateHolder certificate) throws Exception {
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key), certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSProcessableByteArray signedContent = new CMSProcessableByteArray(content);
        byte[] detached = generator.generate(signedContent, false).getEncoded("DER");

        // Fails the build if, for instance, the key is not the one of the certificate
        for (SignerInformation signer : new CMSSignedData(signedContent, detached).getSignerInfos()) {
            if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
                throw new IllegalStateException("The signature does not match the certificate");
            }
        }
        return detached;
    }
}
