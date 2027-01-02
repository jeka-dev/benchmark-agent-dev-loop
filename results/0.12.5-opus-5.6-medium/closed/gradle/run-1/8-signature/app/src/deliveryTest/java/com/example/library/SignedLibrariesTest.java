package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.bouncycastle.asn1.ASN1Encoding;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Checks the files the build writes next to the runnable jar. */
class SignedLibrariesTest {

    private final Path jar = Path.of(System.getProperty("delivery.jar"));
    private final Path libraries = jar.resolveSibling("libraries.json");
    private final Path signature = jar.resolveSibling("libraries.json.p7s");

    @Test
    void listsLibrariesOfJarSortedByName() throws Exception {
        Map<String, String> expected = new TreeMap<>();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(jar))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().endsWith(".jar")) {
                    String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                    byte[] hash = MessageDigest.getInstance("SHA-256").digest(zip.readAllBytes());
                    expected.put(name, HexFormat.of().formatHex(hash));
                }
            }
        }

        Map<String, String> actual = new LinkedHashMap<>();
        for (JsonNode library : new JsonMapper().readTree(libraries.toFile())) {
            assertThat(library.propertyNames()).containsExactly("file", "sha256");
            actual.put(library.get("file").stringValue(), library.get("sha256").stringValue());
        }

        assertThat(actual).isNotEmpty().containsExactlyEntriesOf(expected);
    }

    @Test
    void doesNotEmbedLibrariesOfBuild() throws Exception {
        assertThat(Files.readString(libraries)).doesNotContain("bcpkix", "bcprov", "json-schema-validator");
    }

    @Test
    void signatureIsDetachedAndVerifiesWithCertificate() throws Exception {
        byte[] der = Files.readAllBytes(signature);
        assertThat(ASN1Primitive.fromByteArray(der).getEncoded(ASN1Encoding.DER)).isEqualTo(der);
        assertThat(new CMSSignedData(der).isDetachedSignature()).isTrue();

        X509Certificate certificate = certificate();
        CMSSignedData signed = new CMSSignedData(new CMSProcessableByteArray(Files.readAllBytes(libraries)), der);
        assertThat(signed.getCertificates().getMatches(null))
                .containsExactly(new X509CertificateHolder(certificate.getEncoded()));
        assertThat(signed.getSignerInfos().getSigners()).hasSize(1);
        assertThat(verify(signed, certificate)).isTrue();
    }

    @Test
    void signatureDoesNotVerifyModifiedList() throws Exception {
        byte[] modified = Files.readAllBytes(libraries);
        modified[modified.length / 2] ^= 1;
        CMSSignedData signed =
                new CMSSignedData(new CMSProcessableByteArray(modified), Files.readAllBytes(signature));

        assertThatThrownBy(() -> verify(signed, certificate())).isInstanceOf(CMSException.class);
    }

    private static boolean verify(CMSSignedData signed, X509Certificate certificate) throws Exception {
        SignerInformation signer = signed.getSignerInfos().getSigners().iterator().next();
        return signer.verify(new JcaSimpleSignerInfoVerifierBuilder().build(certificate));
    }

    private static X509Certificate certificate() throws Exception {
        try (InputStream in = Files.newInputStream(Path.of("signing/certificate.pem"))) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
    }
}
