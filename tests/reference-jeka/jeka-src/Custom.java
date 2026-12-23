import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@JkDep("com.networknt:json-schema-validator:1.5.6")
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.80")
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private final ObjectMapper mapper = new ObjectMapper();

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        JkProjectCompilation compilation = project.compilation;
        Path resources = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(resources);
        compilation.preCompileActions.insertBefore("icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> icons(resources.resolve("static/icons")));
        compilation.addSourceGenerator("genres", this::genres);
        project.pack.actions.append("sign-libraries", () -> {
            try {
                sign(project.artifactLocator.getMainArtifactPath());
            } catch (Exception e) {
                throw new IllegalStateException("Cannot sign the list of libraries: " + e.getMessage(), e);
            }
        });
    }

    private void icons(Path dir) {
        Path zip = getBaseDir().resolve(".jeka-work/downloads/icons.zip");
        if (!Files.exists(zip)) {
            JkPathFile part = JkPathFile.of(zip.resolveSibling("icons.part")).fetchContentFrom(ICONS_URL);
            if (!"100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f".equals(part.checksum("SHA-256"))) {
                throw new IllegalStateException("Wrong SHA-256 for " + ICONS_URL);
            }
            part.move(zip);
        }
        JkPathTree.of(dir).createIfNotExists().deleteContent();
        try (JkZipTree tree = JkZipTree.of(zip)) {
            for (Path svg : tree.andMatching("**/book*.svg").getFiles()) {  // JkPathFile.copyToDir fails with JeKa 0.12.2
                Files.copy(svg, dir.resolve(svg.getFileName().toString()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<String> names = JkPathTree.of(dir).stream().excludeDirectories()
                .map(p -> p.getFileName().toString()).sorted().toList();
        write(dir.resolve("index.json"), names);
    }

    private void genres(Path dir) {
        try {
            JsonNode genres = mapper.readTree(getBaseDir().resolve("catalog/genres.json").toFile());
            Set<ValidationMessage> errors = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
                    .getSchema(Files.readString(getBaseDir().resolve("catalog/genres.schema.json"))).validate(genres);
            if (!errors.isEmpty()) {
                throw new IllegalStateException("catalog/genres.json is not valid: " + errors);
            }
            List<String> constants = new ArrayList<>();
            for (JsonNode g : genres) {
                constants.add("    %s(%s, %s, %s)".formatted(g.get("code").asText(),
                        mapper.writeValueAsString(g.get("label").asText()), g.get("shelf"), g.get("minAge")));
            }
            JkPathFile.of(dir.resolve("library/Genre.java")).write("""
                    package library;

                    public enum Genre {
                    %s;

                        public final String label;
                        public final int shelf;
                        public final Integer minAge;

                        Genre(String label, int shelf, Integer minAge) {
                            this.label = label;
                            this.shelf = shelf;
                            this.minAge = minAge;
                        }
                    }
                    """.formatted(String.join(",\n", constants)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void sign(Path jar) throws Exception {
        Map<String, String> libraries = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> e.getName().matches("BOOT-INF/lib/.+\\.jar")).toList()) {
                byte[] hash = MessageDigest.getInstance("SHA-256").digest(zip.getInputStream(entry).readAllBytes());
                libraries.put(entry.getName().substring("BOOT-INF/lib/".length()), HexFormat.of().formatHex(hash));
            }
        }
        Path list = jar.resolveSibling("libraries.json");
        write(list, libraries.entrySet().stream().map(e -> Map.of("file", e.getKey(), "sha256", e.getValue())).toList());

        BouncyCastleProvider bc = new BouncyCastleProvider();
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        PrivateKey key = new JcaPEMKeyConverter().getPrivateKey(((PKCS8EncryptedPrivateKeyInfo) pem("key.pem"))
                .decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(bc)
                        .build(password.toCharArray())));
        X509CertificateHolder certificate = (X509CertificateHolder) pem("certificate.pem");
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder().setProvider(bc)
                .build("SHA256withRSA", key, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate)));
        Files.write(jar.resolveSibling("libraries.json.p7s"),
                generator.generate(new CMSProcessableByteArray(Files.readAllBytes(list)), false).getEncoded());
    }

    private Object pem(String name) throws IOException {
        try (PEMParser parser = new PEMParser(Files.newBufferedReader(getBaseDir().resolve("signing/" + name)))) {
            return parser.readObject();
        }
    }

    private void write(Path file, Object value) {
        try {
            JkPathFile.of(file).createIfNotExists().write(mapper.writeValueAsString(value));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
