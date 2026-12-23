import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Collectors;

import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, which serves them at /icons/.")
class IconsKBean extends KBean {

    private static final String URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static' at the root of the application
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        Path archive = download();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent(); // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(archive)) {
            names = zip.stream().excludeDirectories()
                    .filter(file -> isBookIcon(file.getFileName().toString()))
                    .map(file -> copy(file, iconsDir))
                    .sorted()
                    .toList();
        }
        // These names need no JSON escaping
        String index = names.stream().collect(Collectors.joining("\", \"", "[\"", "\"]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    private static boolean isBookIcon(String fileName) {
        return fileName.startsWith("book") && fileName.endsWith(".svg");
    }

    /** Returns the name of the copied file. */
    private static String copy(Path file, Path dir) {
        String name = file.getFileName().toString();
        try {
            Files.copy(file, dir.resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return name;
    }

    /**
     * Returns the archive, downloaded only once, as '.jeka-work' survives a clean. The archive gets its final name
     * only once verified, so that an interrupted download is never reused.
     */
    private Path download() {
        JkPathFile archive = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + SHA_256 + ".zip"));
        if (archive.exists() && SHA_256.equals(archive.checksum("SHA-256"))) {
            return archive.get();
        }
        JkLog.info("Downloading %s", URL);
        JkPathFile download = JkPathFile.of(archive.get().resolveSibling(SHA_256 + ".part"));
        download.fetchContentFrom(URL);
        String actual = download.checksum("SHA-256");
        if (!SHA_256.equals(actual)) {
            download.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + SHA_256 + " for " + URL + " but got " + actual);
        }
        return download.move(archive.get(), StandardCopyOption.REPLACE_EXISTING).get();
    }

}
