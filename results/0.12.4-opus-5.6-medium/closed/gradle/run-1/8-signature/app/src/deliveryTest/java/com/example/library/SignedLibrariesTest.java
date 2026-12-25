package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.junit.jupiter.api.Test;

class SignedLibrariesTest {

    private static final Path JAR = Path.of(System.getProperty("delivery.jar"));
    private static final Path LIBRARIES = JAR.resolveSibling("libraries.json");
    private static final Path SIGNATURE = JAR.resolveSibling("libraries.json.p7s");

    @Test
    void listsTheEmbeddedLibrariesSortedByName() throws Exception {
        Map<String, String> expected = new TreeMap<>();
        try (JarFile jar = new JarFile(JAR.toFile())) {
            for (JarEntry entry : jar.stream().filter(e -> e.getName().endsWith(".jar")).toList()) {
                byte[] content = jar.getInputStream(entry).readAllBytes();
                expected.put(Path.of(entry.getName()).getFileName().toString(), HexFormat.of()
                        .formatHex(MessageDigest.getInstance("SHA-256").digest(content)));
            }
        }

        List<Map<String, String>> libraries = JsonPath.read(Files.readString(LIBRARIES), "$");

        assertThat(libraries).isNotEmpty().isEqualTo(expected.entrySet().stream()
                .map(library -> Map.of("file", library.getKey(), "sha256", library.getValue()))
                .toList());
    }

    @Test
    void doesNotEmbedTheLibrariesOfTheBuild() throws Exception {
        List<String> files = JsonPath.read(Files.readString(LIBRARIES), "$[*].file");

        assertThat(files).noneMatch(file -> file.matches("(bc(pkix|prov|util)|json-schema|javapoet|mapstruct-proc).*"));
    }

    @Test
    void listIsSignedWithTheCertificate() throws Exception {
        X509Certificate certificate;
        try (InputStream in = Files.newInputStream(Path.of("signing/certificate.pem"))) {
            certificate = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
        byte[] signature = Files.readAllBytes(SIGNATURE);

        assertThat(new CMSSignedData(signature).isDetachedSignature()).isTrue();
        CMSSignedData signedData =
                new CMSSignedData(new CMSProcessableByteArray(Files.readAllBytes(LIBRARIES)), signature);
        assertThat(signedData.getCertificates().getMatches(null))
                .containsExactly(new X509CertificateHolder(certificate.getEncoded()));
        assertThat(signedData.getSignerInfos().getSigners()).hasSize(1);
        SignerInformation signer = signedData.getSignerInfos().iterator().next();
        assertThat(signer.getDigestAlgorithmID().getAlgorithm()).isEqualTo(NISTObjectIdentifiers.id_sha256);
        assertThat(signer.getEncryptionAlgOID()).isIn(
                PKCSObjectIdentifiers.rsaEncryption.getId(),
                PKCSObjectIdentifiers.sha256WithRSAEncryption.getId());
        assertThat(signer.verify(new JcaSimpleSignerInfoVerifierBuilder().build(certificate.getPublicKey()))).isTrue();
    }
}
