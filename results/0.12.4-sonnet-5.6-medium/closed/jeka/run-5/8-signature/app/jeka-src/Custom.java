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
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Build tasks: generates the Genre enum, embeds the 'book' icons of Bootstrap Icons (served under /icons), and signs
 * the list of the embedded libraries.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-library-list", () -> LibraryList.writeAndSign(
                project.artifactLocator.getMainArtifactPath().toAbsolutePath(), getBaseDir().resolve("signing")));
        JkProjectCompilation compilation = project.compilation;
        compilation.addSourceGenerator("genres",
                sourceDir -> GenreGenerator.generate(getBaseDir().resolve("catalog"), sourceDir));
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path targetDir) {
        Path zipFile = downloadIcons();
        JkPathTree.of(targetDir).createIfNotExists().deleteContent(); // nothing left from a previous build
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            // Sorted by file name. Directories of the zip are dropped
            Map<String, ZipEntry> icons = new TreeMap<>();
            zip.stream().filter(entry -> !entry.isDirectory()).forEach(entry -> {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                // The pattern also guarantees that a name is safe as a file name and inside a JSON string
                if (name.matches("book[A-Za-z0-9._-]*\\.svg") && icons.put(name, entry) != null) {
                    throw new IllegalStateException("Several icons are named " + name);
                }
            });
            if (icons.isEmpty()) {
                throw new IllegalStateException("No book icon found in " + ICONS_URL);
            }
            for (var icon : icons.entrySet()) {
                try (InputStream content = zip.getInputStream(icon.getValue())) {
                    Files.copy(content, targetDir.resolve(icon.getKey()));
                }
            }
            String index = icons.keySet().stream()
                    .map(name -> "\"" + name + "\"")
                    .collect(Collectors.joining(",", "[", "]"));
            JkPathFile.of(targetDir.resolve("index.json")).write(index);
            JkLog.info("%s icons embedded.", icons.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Downloads the archive once, in .jeka-work which survives '--clean'. Its checksum is verified on each build. */
    private Path downloadIcons() {
        Path file = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-1.11.3.zip").toAbsolutePath();
        if (!Files.exists(file)) {
            // Under another name until it is complete and checked
            JkPathFile part = JkPathFile.of(file.resolveSibling(file.getFileName() + ".part"))
                    .fetchContentFrom(ICONS_URL);
            verifyChecksum(part);
            part.move(file);
        }
        verifyChecksum(JkPathFile.of(file));
        return file;
    }

    private static void verifyChecksum(JkPathFile file) {
        String actual = file.checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            file.deleteIfExists(); // downloaded again by the next build
            throw new IllegalStateException(
                    "Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL + " but got " + actual);
        }
    }
}
