import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, which serves them at /icons/.")
class Icons extends KBean {

    private static final String URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static'
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path archive = download();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
        List<String> names = extractIcons(archive, iconsDir);
        String index = names.stream()
                .sorted()
                .map(name -> '"' + name + '"')
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Copies the icons as they are, and returns their file names. */
    private static List<String> extractIcons(Path archive, Path iconsDir) {
        List<String> names = new ArrayList<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        Files.copy(content, iconsDir.resolve(name));
                    }
                    names.add(name);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return names;
    }

    /** Returns the archive, downloaded once and kept in .jeka-work. Its checksum is verified on each build. */
    private Path download() {
        JkPathFile archive = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + SHA_256 + ".zip"));
        if (archive.exists() && SHA_256.equals(archive.checksum("SHA-256"))) {
            return archive.get();
        }
        archive.deleteIfExists();
        JkLog.info("Download %s", URL);
        archive.fetchContentFrom(URL);
        String actual = archive.checksum("SHA-256");
        if (!SHA_256.equals(actual)) {
            archive.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + SHA_256 + " for " + URL + " but got " + actual);
        }
        return archive.get();
    }

}
