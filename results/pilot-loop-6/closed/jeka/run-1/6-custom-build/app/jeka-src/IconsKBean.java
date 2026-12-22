import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLocator;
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
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, as static resources served under /icons.")
class IconsKBean extends KBean {

    private static final String URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    /** Directory of the static resources served by Spring Boot under /icons. */
    private static final String ICONS_DIR = "static/icons";

    /** Generates the icons next to the compiled classes, each time the project is compiled. */
    @JkPostInit
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        compilation.preCompileActions.append("embed-icons",
                () -> embedIcons(compilation.layout.resolveClassDir().resolve(ICONS_DIR)));
    }

    private static void embedIcons(Path iconsDir) {
        try {
            List<String> names = extractIcons(fetchArchive(), iconsDir);
            String index = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
            Files.writeString(iconsDir.resolve("index.json"), index);
            JkLog.info("%s icons embedded.", names.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the verified archive, downloaded only if it is not in the JeKa cache yet. */
    private static Path fetchArchive() throws IOException {
        Path cached = JkLocator.getCachedUrlContentDir().resolve(SHA_256 + ".zip");
        if (Files.exists(cached) && sha256(cached).equalsIgnoreCase(SHA_256)) {
            return cached;
        }
        JkLog.info("Downloading %s", URL);
        Path download = Files.createTempFile(cached.getParent(), "icons-", ".tmp");
        try {
            JkPathFile.of(download).fetchContentFrom(URL);
            String actual = sha256(download);
            if (!actual.equalsIgnoreCase(SHA_256)) {
                throw new IllegalStateException(
                        "Unexpected SHA-256 for " + URL + ": expected " + SHA_256 + " but was " + actual);
            }
            return Files.move(download, cached, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(download);
        }
    }

    /** Copies the book icons as they are, and returns their names in alphabetical order. */
    private static List<String> extractIcons(Path archive, Path iconsDir) throws IOException {
        Files.createDirectories(iconsDir);
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream icon = zip.getInputStream(entry)) {
                        Files.copy(icon, iconsDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                    }
                    names.add(name);
                }
            }
        }
        return List.copyOf(names);
    }

    private static String sha256(Path file) {
        return JkPathFile.of(file).checksum("SHA-256");
    }

}
