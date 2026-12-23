import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Embeds in the jar the Bootstrap icons of books, fetched at build time and served at /icons/. */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;

        // Absolute: a relative path would be resolved against the base directory
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);

        // Spring Boot serves the content of 'static' over HTTP
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        Path zip = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent(); // nothing left from the previous build
        TreeSet<String> names = extractIcons(zip, iconsDir);
        String index = names.stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Extracts the icons directly in the specified directory, and returns their sorted file names. */
    private static TreeSet<String> extractIcons(Path zip, Path iconsDir) {
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zipFile = new ZipFile(zip.toFile())) {
            for (ZipEntry entry : zipFile.stream().toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (var content = zipFile.getInputStream(entry)) {
                        Files.copy(content, iconsDir.resolve(name)); // fails if two icons have the same name
                    }
                    names.add(name);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return names;
    }

    /** Returns the file at the specified url, kept in .jeka-work so that it is downloaded only once. */
    private Path download(String url, String sha256) {
        JkPathFile cached = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + sha256));
        if (cached.exists() && sha256.equals(cached.checksum("SHA-256"))) {
            return cached.get();
        }
        JkPathFile downloaded = JkPathFile.of(cached.get().resolveSibling(sha256 + ".part"));
        downloaded.deleteIfExists();
        downloaded.fetchContentFrom(url);
        String actual = downloaded.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            downloaded.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        try {
            return Files.move(downloaded.get(), cached.get(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
