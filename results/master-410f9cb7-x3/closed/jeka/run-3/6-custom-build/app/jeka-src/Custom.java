import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Embeds the book icons of Bootstrap Icons in the jar, with an index of their names. Spring Boot serves them at /icons/.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;

        // In jeka-output, not in the sources
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        Path archive = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        try (JkZipTree zip = JkZipTree.of(archive)) {
            List<Path> icons = zip.stream().excludeDirectories()
                    .filter(file -> isBookIcon(file.getFileName().toString()))
                    .toList();
            for (Path icon : icons) {
                Files.copy(icon, iconsDir.resolve(icon.getFileName().toString()));
            }
            // The names hold no character to escape in JSON
            String index = icons.stream()
                    .map(icon -> icon.getFileName().toString())
                    .sorted()
                    .map(name -> "\"" + name + "\"")
                    .collect(Collectors.joining(",", "[", "]"));
            JkPathFile.of(iconsDir.resolve("index.json")).write(index);
            JkLog.info("%s icons embedded.", icons.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean isBookIcon(String fileName) {
        return fileName.startsWith("book") && fileName.endsWith(".svg");
    }

    /**
     * Downloads the file, unless a previous build did: .jeka-work survives --clean. Its checksum is verified each time.
     */
    private Path download(String url, String sha256) {
        JkPathFile file = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + sha256 + ".zip"));
        if (!file.exists() || !sha256.equals(file.checksum("SHA-256"))) {
            JkLog.info("Download %s", url);
            file.fetchContentFrom(url);
        }
        String actual = file.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            file.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        return file.get();
    }

}
