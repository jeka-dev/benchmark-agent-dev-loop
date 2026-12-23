import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Embeds the book icons of Bootstrap Icons in the jar, with an index of their names. Spring Boot serves them at /icons.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;

        // In jeka-output. Absolute, as a relative path is resolved against the base directory
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        Path zip = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        List<String> names = extractBookIcons(zip, iconsDir);
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        String index = names.stream().sorted()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Copies the icons, unchanged and without their folder, and returns their names. */
    private static List<String> extractBookIcons(Path zip, Path targetDir) {
        List<String> names = new ArrayList<>();
        try (ZipFile zipFile = new ZipFile(zip.toFile())) {
            for (ZipEntry entry : zipFile.stream().toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream content = zipFile.getInputStream(entry)) {
                        Files.copy(content, targetDir.resolve(name));
                    }
                    names.add(name);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return names;
    }

    /** Downloads the file once: it is kept in .jeka-work, and checked on each build. */
    private Path download(String url, String sha256) {
        JkPathFile file = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + sha256));
        if (file.exists() && sha256.equals(file.checksum("SHA-256"))) {
            return file.get();
        }
        file.deleteIfExists();   // truncated by an interrupted download, for example
        JkLog.info("Download %s", url);
        file.fetchContentFrom(url);
        String actual = file.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            file.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        return file.get();
    }

}
