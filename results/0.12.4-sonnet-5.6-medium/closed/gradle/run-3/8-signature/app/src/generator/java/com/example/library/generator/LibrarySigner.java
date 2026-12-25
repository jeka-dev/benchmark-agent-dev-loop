package com.example.library.generator;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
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
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build tool, not part of the application: lists the libraries embedded in the runnable jar and signs the list.
 * Arguments: the jar, the encrypted private key and the certificate. The password comes from SIGNING_PASSWORD.
 */
public final class LibrarySigner {

    private static final Provider BC = new BouncyCastleProvider();

    public record Library(String file, String sha256) {
    }

    private LibrarySigner() {
    }

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // A failure must not leave the files of an earlier build next to the new jar.
        Files.deleteIfExists(list);
        Files.deleteIfExists(signature);

        // Not passed as an argument, which other users of the machine could see.
        String password = System.getenv("SIGNING_PASSWORD");
        PrivateKey key = readKey(Path.of(args[1]), password != null ? password : "library-demo");
        X509CertificateHolder certificate = readCertificate(Path.of(args[2]));

        byte[] content = JsonMapper.builder().build().writeValueAsBytes(librariesOf(jar));
        byte[] signed = sign(content, key, certificate);

        Files.write(list, content);
        Files.write(signature, signed);
    }

    private static List<Library> librariesOf(Path jar) throws IOException, NoSuchAlgorithmException {
        var libraries = new TreeMap<String, String>();
        try (var zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName();
                if (name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                        libraries.put(name.substring("BOOT-INF/lib/".length()), HexFormat.of().formatHex(hash));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        return libraries.entrySet().stream().map(e -> new Library(e.getKey(), e.getValue())).toList();
    }

    private static PrivateKey readKey(Path file, String password) throws IOException, OperatorCreationException {
        try (Reader reader = Files.newBufferedReader(file); var pem = new PEMParser(reader)) {
            if (!(pem.readObject() instanceof PKCS8EncryptedPrivateKeyInfo encrypted)) {
                throw new IllegalStateException(file + " is not an encrypted PKCS#8 private key");
            }
            var decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(BC).build(password.toCharArray());
            try {
                return new JcaPEMKeyConverter().setProvider(BC)
                        .getPrivateKey(encrypted.decryptPrivateKeyInfo(decryptor));
            } catch (PKCSException e) {
                System.err.println("Cannot decrypt " + file + ": wrong password? Check SIGNING_PASSWORD.");
                System.exit(1);
                return null;
            }
        }
    }

    private static X509CertificateHolder readCertificate(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); var pem = new PEMParser(reader)) {
            if (!(pem.readObject() instanceof X509CertificateHolder certificate)) {
                throw new IllegalStateException(file + " is not a certificate");
            }
            return certificate;
        }
    }

    private static byte[] sign(byte[] content, PrivateKey key, X509CertificateHolder certificate)
            throws CMSException, OperatorCreationException, CertificateException, IOException {
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC).build(key);
        var digests = new JcaDigestCalculatorProviderBuilder().setProvider(BC).build();

        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        // false: detached, the content is not copied into the signature.
        byte[] signed = generator.generate(new CMSProcessableByteArray(content), false).getEncoded("DER");

        // Fails the build if the key and the certificate do not belong together, or the certificate has expired.
        X509Certificate x509 = new JcaX509CertificateConverter().setProvider(BC).getCertificate(certificate);
        x509.checkValidity();
        var verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(x509);
        for (SignerInformation info : new CMSSignedData(new CMSProcessableByteArray(content), signed)
                .getSignerInfos()) {
            if (!info.verify(verifier)) {
                throw new IllegalStateException("The private key does not match the certificate");
            }
        }
        return signed;
    }
}
