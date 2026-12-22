import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProject;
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

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, which serves them under /icons.")
class Icons extends KBean {

    private static final String VERSION = "1.11.3";

    private static final String URL = "https://github.com/twbs/icons/releases/download/v" + VERSION
            + "/bootstrap-icons-" + VERSION + ".zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    /** Spring Boot serves the content of the 'static' folder of the classpath. */
    private static final String RESOURCE_DIR = "static/icons";

    /** Runs before each compilation, in jeka-output: the generated files are then handled as any other resource. */
    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        String generatorName = "icons";
        project.compilation.addSourceGenerator(generatorName, this::generate);
        project.compilation.layout.addResources(project.compilation.layout.resolveGeneratedSourceDir()
                .resolve(generatorName).toAbsolutePath());
    }

    private void generate(Path generatedDir) {
        JkPathTree.of(generatedDir).deleteContent();
        Path iconDir = generatedDir.resolve(RESOURCE_DIR);
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(fetchArchive().toFile())) {
            Files.createDirectories(iconDir);
            for (ZipEntry entry : zip.stream().filter(entry -> !entry.isDirectory()).toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        Files.copy(content, iconDir.resolve(name));
                    }
                    names.add(name);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        JkPathFile.of(iconDir.resolve("index.json")).write(toJson(List.copyOf(names)));
        JkLog.info("%s icons extracted from %s", names.size(), URL);
    }

    /** Returns the verified archive, downloaded only if a previous build has not left a valid one. */
    private Path fetchArchive() throws IOException {
        Path archive = getBaseDir().resolve(JkLocator.JEKA_WORK_PATH).resolve("downloads")
                .resolve("bootstrap-icons-" + VERSION + ".zip");
        if (Files.exists(archive) && SHA_256.equals(sha256(archive))) {
            return archive;
        }
        JkLog.info("Download %s", URL);
        Path download = archive.resolveSibling(archive.getFileName() + ".part");
        JkPathFile.of(download).fetchContentFrom(URL);
        String actual = sha256(download);
        if (!SHA_256.equals(actual)) {
            Files.delete(download);
            throw new IllegalStateException(
                    "Wrong SHA-256 for " + URL + ": expected " + SHA_256 + " but was " + actual);
        }
        return Files.move(download, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String sha256(Path file) {
        return JkPathFile.of(file).checksum("SHA-256").toLowerCase();
    }

    /** The names hold no character to escape. */
    private static String toJson(List<String> names) {
        return names.stream().collect(Collectors.joining("\",\"", "[\"", "\"]"));
    }
}
