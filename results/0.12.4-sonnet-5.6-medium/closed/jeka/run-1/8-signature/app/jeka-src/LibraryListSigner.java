import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.ASN1Encoding;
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
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;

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
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;

/** Writes the list of the libraries embedded in a bootable jar, and signs it. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
class LibraryListSigner {

    private static final String LIBRARY_DIR = "BOOT-INF/lib/";

    private static final BouncyCastleProvider PROVIDER = new BouncyCastleProvider();

    void sign(Path jar, Path keyFile, Path certificateFile, String password) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        try {
            // A failure must not leave the files of a previous build next to the new jar
            Files.deleteIfExists(list);
            Files.deleteIfExists(signature);

            Map<String, String> libraries = hashLibraries(jar);
            byte[] content = toJson(libraries).getBytes(StandardCharsets.UTF_8);
            byte[] signed = signDetached(content, readKey(keyFile, password), readCertificate(certificateFile));
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("%s libraries listed and signed in %s.", libraries.size(), list.getFileName());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException | OperatorCreationException | CMSException e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    /** SHA-256 of each library of the jar, sorted by file name. */
    private static Map<String, String> hashLibraries(Path jar) throws IOException, GeneralSecurityException {
        Map<String, String> result = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> entries = zip.stream()
                    .filter(entry -> !entry.isDirectory() && entry.getName().startsWith(LIBRARY_DIR))
                    .toList();
            for (ZipEntry entry : entries) {
                try (InputStream content = zip.getInputStream(entry)) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                    result.put(entry.getName().substring(LIBRARY_DIR.length()), HexFormat.of().formatHex(digest));
                }
            }
        }
        if (result.isEmpty()) {
            throw new IllegalStateException("No library found in " + LIBRARY_DIR + " of " + jar);
        }
        return result;
    }

    private static String toJson(Map<String, String> libraries) {
        // File names of Maven artifacts hold no character to escape
        return libraries.entrySet().stream()
                .map(library -> "  {\"file\": \"%s\", \"sha256\": \"%s\"}"
                        .formatted(library.getKey(), library.getValue()))
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    private static PrivateKey readKey(Path keyFile, String password) throws IOException, OperatorCreationException {
        try (Reader reader = Files.newBufferedReader(keyFile); PEMParser parser = new PEMParser(reader)) {
            if (!(parser.readObject() instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
                throw new IllegalStateException(keyFile + " is not an encrypted PKCS#8 private key");
            }
            PrivateKeyInfo key;
            try {
                key = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                        .setProvider(PROVIDER)
                        .build(password.toCharArray()));
            } catch (PKCSException e) {
                throw new IllegalStateException(
                        "Cannot decrypt " + keyFile + ": wrong password? Check SIGNING_PASSWORD.", e);
            }
            return new JcaPEMKeyConverter().setProvider(PROVIDER).getPrivateKey(key);
        }
    }

    private static X509Certificate readCertificate(Path file) throws IOException, CertificateException {
        try (Reader reader = Files.newBufferedReader(file); PEMParser parser = new PEMParser(reader)) {
            if (!(parser.readObject() instanceof X509CertificateHolder certificate)) {
                throw new IllegalStateException(file + " is not a certificate");
            }
            return new JcaX509CertificateConverter().setProvider(PROVIDER).getCertificate(certificate);
        }
    }

    /** Detached CMS signature, DER encoded, holding the certificate. */
    private static byte[] signDetached(byte[] content, PrivateKey key, X509Certificate certificate)
            throws GeneralSecurityException, OperatorCreationException, CMSException, IOException {
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(PROVIDER).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(PROVIDER).build();
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(content), false);
        verify(content, signed, certificate);
        return signed.toASN1Structure().getEncoded(ASN1Encoding.DER);
    }

    /** Catches a key that doesn't match the certificate, which would give a signature nobody can verify. */
    private static void verify(byte[] content, CMSSignedData signed, X509Certificate certificate)
            throws OperatorCreationException, CMSException {
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(PROVIDER).build(certificate);
        var detached = new CMSSignedData(new CMSProcessableByteArray(content), signed.toASN1Structure());
        for (SignerInformation signerInfo : detached.getSignerInfos()) {
            if (!signerInfo.verify(verifier)) {
                throw new IllegalStateException("The private key doesn't match the certificate");
            }
        }
    }
}
