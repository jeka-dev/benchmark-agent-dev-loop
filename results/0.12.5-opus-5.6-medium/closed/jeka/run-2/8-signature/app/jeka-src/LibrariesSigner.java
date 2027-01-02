import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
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

/** Lists the libraries embedded in the runnable jar in libraries.json, and signs this file. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")   // library of the build only: not in the jar of the application
class LibrariesSigner {

    private static final String LIBRARIES_DIR = "BOOT-INF/lib/";

    private final Provider provider = new BouncyCastleProvider();
    private final Path keyFile;
    private final Path certificateFile;
    private final char[] password;

    LibrariesSigner(Path signingDir, String password) {
        this.keyFile = signingDir.resolve("key.pem");
        this.certificateFile = signingDir.resolve("certificate.pem");
        this.password = password.toCharArray();
    }

    /** Writes libraries.json and libraries.json.p7s next to the jar, and returns the number of libraries. */
    int listAndSign(Path jar) {
        JkPathFile list = JkPathFile.of(jar.resolveSibling("libraries.json"));
        JkPathFile signature = JkPathFile.of(jar.resolveSibling("libraries.json.p7s"));
        // If this fails, the files of a previous build must not be taken for the ones of this jar
        list.deleteIfExists();
        signature.deleteIfExists();
        try {
            Map<String, String> libraries = checksumsOfLibraries(jar);
            byte[] json = toJson(libraries).getBytes(StandardCharsets.UTF_8);
            byte[] signed = sign(json);
            list.write(json);
            signature.write(signed);
            return libraries.size();
        } catch (IOException | GeneralSecurityException | OperatorException | CMSException e) {
            throw new IllegalStateException("Can't sign the libraries of " + jar + ": " + e.getMessage(), e);
        }
    }

    /** Returns the SHA-256 of the libraries by file name, sorted. */
    private static Map<String, String> checksumsOfLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> checksums = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> entries = zip.stream()
                    .filter(entry -> entry.getName().startsWith(LIBRARIES_DIR) && entry.getName().endsWith(".jar"))
                    .toList();
            for (ZipEntry entry : entries) {
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    checksums.put(entry.getName().substring(LIBRARIES_DIR.length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (checksums.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARIES_DIR + " of " + jar);
        }
        return checksums;
    }

    private static String toJson(Map<String, String> checksums) {
        return checksums.entrySet().stream()
                .map(entry -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    /** Returns a detached CMS signature, in DER format. */
    private byte[] sign(byte[] content)
            throws IOException, GeneralSecurityException, OperatorException, CMSException {
        X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder.class);
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(readKey());
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()).build(signer, certificate));
        generator.addCertificate(certificate);
        CMSSignedData signedData = generator.generate(new CMSProcessableByteArray(content), false);
        verify(signedData, certificate);
        return signedData.toASN1Structure().getEncoded(ASN1Encoding.DER);
    }

    private void verify(CMSSignedData signedData, X509CertificateHolder certificate)
            throws GeneralSecurityException, OperatorException, CMSException {
        SignerInformation signer = signedData.getSignerInfos().iterator().next();
        if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
            throw new IllegalStateException(certificateFile + " is not the certificate of " + keyFile);
        }
    }

    private PrivateKey readKey() throws IOException {
        PKCS8EncryptedPrivateKeyInfo encrypted = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo.class);
        try {
            PrivateKeyInfo key = encrypted.decryptPrivateKeyInfo(
                    new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password));
            return new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(key);
        } catch (PKCSException | OperatorException | IOException e) {
            throw new IllegalStateException("Can't decrypt " + keyFile
                    + ": wrong password? It is the value of SIGNING_PASSWORD", e);
        }
    }

    private static <T> T readPem(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            Object content = parser.readObject();
            if (!type.isInstance(content)) {
                throw new IllegalStateException(file + " doesn't hold the expected " + type.getSimpleName());
            }
            return type.cast(content);
        }
    }
}
