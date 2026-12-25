import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Additions to the build: the 'Genre' enum, the embedded icons, and the signed list of the embedded libraries. */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        // Once the jar is created
        project.pack.actions.append("sign-library-list", () -> LibraryListSigner.sign(
                project.artifactLocator.getMainArtifactPath(), getBaseDir().resolve("signing")));

        JkProjectCompilation compilation = project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.addSourceGenerator("genres",
                sourceDir -> GenreEnumGenerator.generate(getBaseDir().resolve("catalog"), sourceDir));
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves what is under 'static'
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconDir) {
        Path zip = downloadIcons();
        JkPathTree.of(iconDir).createIfNotExists().deleteContent();
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zipFile = new ZipFile(zip.toFile())) {
            for (ZipEntry entry : zipFile.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is kept, so nothing can be written outside the target directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!names.add(name)) {
                    throw new IllegalStateException("Several icons are named " + name + " in " + ICONS_URL);
                }
                try (InputStream content = zipFile.getInputStream(entry)) {
                    Files.copy(content, iconDir.resolve(name));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No 'book*.svg' icon found in " + ICONS_URL);
        }
        String json = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloaded once, then kept in '.jeka-work', which survives '--clean'. The checksum is verified on each build. */
    private Path downloadIcons() {
        Path zip = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-1.11.3.zip");
        if (!Files.exists(zip)) {
            // Under another name until it is complete and checked
            JkPathFile part = JkPathFile.of(zip.resolveSibling(zip.getFileName() + ".part"))
                    .fetchContentFrom(ICONS_URL);
            check(part);
            part.move(zip);
        }
        check(JkPathFile.of(zip));
        return zip;
    }

    private static void check(JkPathFile file) {
        String actual = file.checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            file.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL
                    + " but got " + actual);
        }
    }
}
