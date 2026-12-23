import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, which serves them at /icons/.")
class Icons extends KBean {

    private static final String VERSION = "1.11.3";

    private static final String URL = "https://github.com/twbs/icons/releases/download/v" + VERSION
            + "/bootstrap-icons-" + VERSION + ".zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    /** Runs the task in each build, before the resources are processed. */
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
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent(); // nothing left from the previous build
        try {
            List<String> names = extractIcons(download(), iconsDir);
            String index = names.stream()
                    .sorted()
                    .map(name -> '"' + name + '"')
                    .collect(Collectors.joining(",", "[", "]"));
            Files.writeString(iconsDir.resolve("index.json"), index);
            JkLog.info("%s icons embedded.", names.size());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to embed the icons of " + URL, e);
        }
    }

    /** Downloads the archive, or takes it from .jeka-work, which survives '--clean'. It is checked in both cases. */
    private Path download() throws IOException {
        Path archive = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-" + VERSION + ".zip");
        if (Files.exists(archive) && SHA_256.equals(JkPathFile.of(archive).checksum("SHA-256"))) {
            return archive;
        }
        // Under another name until it is complete and checked
        Path part = archive.resolveSibling(archive.getFileName() + ".part");
        Files.deleteIfExists(part);
        String actual = JkPathFile.of(part).fetchContentFrom(URL).checksum("SHA-256");
        if (!SHA_256.equals(actual)) {
            Files.delete(part);
            throw new IllegalStateException("Expected SHA-256 " + SHA_256 + " for " + URL + " but got " + actual);
        }
        return Files.move(part, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static List<String> extractIcons(Path archive, Path targetDir) throws IOException {
        List<String> names = new ArrayList<>();
        try (FileSystem zip = FileSystems.newFileSystem(archive);
                Stream<Path> paths = Files.walk(zip.getPath("/"))) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    Files.copy(file, targetDir.resolve(name));
                    names.add(name);
                }
            }
        }
        return names;
    }

}
