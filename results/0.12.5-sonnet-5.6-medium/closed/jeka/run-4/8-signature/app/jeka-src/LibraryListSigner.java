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
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in a bootable jar, and signs it. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibraryListSigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    static void sign(Path jar, Path keyFile, Path certificateFile, String password) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // A failed build must not leave the files of a previous one beside the new jar
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            Provider provider = new BouncyCastleProvider();
            PrivateKey key = readKey(keyFile, password, provider);
            X509CertificateHolder certificate = (X509CertificateHolder) readPem(certificateFile);
            List<Map<String, String>> libraries = librariesOf(jar);
            byte[] content = JsonMapper.shared().writerWithDefaultPrettyPrinter()
                    .writeValueAsString(libraries)
                    .getBytes(StandardCharsets.UTF_8);
            byte[] signed = signDetached(content, key, certificate, provider);
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("List of %s libraries signed in %s", libraries.size(), signature.getFileName());
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Can't sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private static List<Map<String, String>> librariesOf(Path jar) throws Exception {
        TreeMap<String, String> hashes = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                if (!entry.isDirectory() && entry.getName().startsWith(LIBRARY_DIR)) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        hashes.put(entry.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (hashes.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        return hashes.entrySet().stream().map(library -> {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("file", library.getKey());
            item.put("sha256", library.getValue());
            return item;
        }).toList();
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }

    private static PrivateKey readKey(Path file, String password, Provider provider) throws Exception {
        PKCS8EncryptedPrivateKeyInfo encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo info;
        try {
            info = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(provider)
                    .build(password.toCharArray()));
        } catch (Exception e) {
            throw new IllegalStateException("Can't decrypt " + file + ": wrong password? "
                    + "It is read from the SIGNING_PASSWORD environment variable.", e);
        }
        return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(info);
    }

    private static byte[] signDetached(byte[] content, PrivateKey key, X509CertificateHolder certificate,
            Provider provider) throws Exception {
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(provider).build();
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificate(certificate);
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");
        verify(content, signature, certificate, provider);
        return signature;
    }

    /** Catches a certificate that doesn't match the key. */
    private static void verify(byte[] content, byte[] signature, X509CertificateHolder certificate,
            Provider provider) throws Exception {
        CMSSignedData signedData = new CMSSignedData(new CMSProcessableByteArray(content), signature);
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate);
        for (SignerInformation signerInfo : signedData.getSignerInfos()) {
            if (!signerInfo.verify(verifier)) {
                throw new IllegalStateException("The signature can't be verified with the certificate");
            }
        }
    }
}
