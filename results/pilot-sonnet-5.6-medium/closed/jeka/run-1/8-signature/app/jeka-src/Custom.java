import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Embeds the 'book*' Bootstrap icons, generates the Genre enum, and signs the list of embedded libraries. */
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
@JkDep("com.networknt:json-schema-validator:3.0.9")
@JkDep("org.slf4j:slf4j-nop:2.0.17")   // the validator logs through SLF4J
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-libraries", () -> LibrarySigner.sign(
                project.artifactLocator.getMainArtifactPath().toAbsolutePath(), getBaseDir().resolve("signing")));
        compilation.addSourceGenerator("genres",
                sourceDir -> GenreGenerator.generate(getBaseDir().resolve("catalog"), sourceDir));
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zip = downloadIcons();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from a previous build
        Map<String, ZipEntry> icons = new TreeMap<>();                 // sorted by file name
        try (ZipFile zipFile = new ZipFile(zip.toFile())) {
            zipFile.stream().filter(entry -> !entry.isDirectory()).forEach(entry -> {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.matches("book[A-Za-z0-9._-]*\\.svg") && icons.put(name, entry) != null) {
                    throw new IllegalStateException("Several icons named " + name + " in " + ICONS_URL);
                }
            });
            if (icons.isEmpty()) {
                throw new IllegalStateException("No 'book*.svg' icon found in " + ICONS_URL);
            }
            for (var icon : icons.entrySet()) {
                try (InputStream content = zipFile.getInputStream(icon.getValue())) {
                    Files.copy(content, iconsDir.resolve(icon.getKey()));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String index = icons.keySet().stream()
                .map(name -> '"' + name + '"')   // the accepted names need no JSON escaping
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", icons.size());
    }

    /** The zip is kept in .jeka-work, which survives '--clean', and is checked on each build. */
    private Path downloadIcons() {
        Path zip = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-1.11.3.zip").toAbsolutePath();
        if (!Files.exists(zip)) {
            // Under another name until it is complete
            Path part = zip.resolveSibling(zip.getFileName() + ".part");
            JkPathFile.of(part).deleteIfExists().fetchContentFrom(ICONS_URL);
            checkSha256(part);
            JkPathFile.of(part).move(zip);
        }
        checkSha256(zip);
        return zip;
    }

    private static void checkSha256(Path file) {
        String actual = JkPathFile.of(file).checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            JkPathFile.of(file).deleteIfExists();   // downloaded again by the next build
            throw new IllegalStateException("Wrong SHA-256 for " + ICONS_URL
                    + ": expected " + ICONS_SHA256 + " but got " + actual);
        }
    }
}
