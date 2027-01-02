import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Provider;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes the list of the libraries embedded in the bootable jar, and signs it. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")   // library of the build only: not in the jar of the application
class LibraryList {

    private static final Provider BC = new BouncyCastleProvider();

    private record Library(String file, String sha256) {
    }

    static void writeAndSign(Path jar, Path signingDir) {
        Path list = jar.resolveSibling("libraries.json");
        Path signature = jar.resolveSibling("libraries.json.p7s");
        // A failure must not leave the files of a previous build next to the new jar
        JkPathFile.of(list).deleteIfExists();
        JkPathFile.of(signature).deleteIfExists();
        try {
            List<Library> libraries = librariesOf(jar);
            // File names of Maven artifacts don't hold characters to be escaped in JSON
            var json = new StringBuilder("[");
            for (Library library : libraries) {
                json.append(json.length() == 1 ? "\n" : ",\n")
                        .append("  {\"file\": \"%s\", \"sha256\": \"%s\"}".formatted(library.file(), library.sha256()));
            }
            byte[] content = json.append("\n]\n").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            byte[] signed = sign(content, signingDir);
            Files.write(list, content);
            Files.write(signature, signed);
            JkLog.info("%s libraries listed and signed.", libraries.size());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
        }
    }

    private static List<Library> librariesOf(Path jar) throws Exception {
        var libraries = new ArrayList<Library>();
        try (var zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName();
                if (name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.readAllBytes());
                        libraries.add(new Library(name.substring(name.lastIndexOf('/') + 1),
                                HexFormat.of().formatHex(hash)));
                    }
                }
            }
        }
        if (libraries.isEmpty()) {
            throw new IllegalStateException("No library found in " + jar);
        }
        libraries.sort(Comparator.comparing(Library::file));
        return libraries;
    }

    /** Detached CMS signature, DER encoded, including the certificate. */
    private static byte[] sign(byte[] content, Path signingDir) throws Exception {
        X509CertificateHolder certificate = (X509CertificateHolder) readPem(signingDir.resolve("certificate.pem"));
        var signer = new JcaContentSignerBuilder("SHA256withRSA").setProvider(BC)
                .build(readKey(signingDir.resolve("key.pem")));
        var generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider(BC).build())
                .build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        byte[] signature = generator.generate(new CMSProcessableByteArray(content), false)
                .getEncoded(ASN1Encoding.DER);

        // Fails if the key doesn't match the certificate, or if the certificate isn't valid at this time
        var signerInfo = new CMSSignedData(new CMSProcessableByteArray(content), signature)
                .getSignerInfos().getSigners().iterator().next();
        if (!signerInfo.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(BC).build(certificate))) {
            throw new IllegalStateException("The signature doesn't match the certificate");
        }
        return signature;
    }

    private static PrivateKey readKey(Path file) throws Exception {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        var encrypted = (PKCS8EncryptedPrivateKeyInfo) readPem(file);
        PrivateKeyInfo key;
        try {
            key = encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                    .setProvider(BC).build(password.toCharArray()));
        } catch (PKCSException e) {
            throw new IllegalStateException(
                    "cannot decrypt " + file + ": wrong password? (see SIGNING_PASSWORD)", e);
        }
        return new JcaPEMKeyConverter().setProvider(BC).getPrivateKey(key);
    }

    private static Object readPem(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file); var parser = new PEMParser(reader)) {
            return parser.readObject();
        }
    }
}
