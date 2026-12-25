import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** Embeds the book icons of Bootstrap in the jar, where Spring Boot serves them at /icons/. */
class Icons extends KBean {

    private static final String URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconDir) {
        Path archive = download();
        JkPathTree.of(iconDir).createIfNotExists().deleteContent(); // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(archive)) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconDir));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + URL);
        }
        // The names of these files need no JSON escaping.
        String json = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the archive once: it is kept in .jeka-work, and its checksum is verified on each build. */
    private Path download() {
        Path archive = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-1.11.3.zip");
        JkPathFile file = JkPathFile.of(archive);
        if (file.exists() && SHA_256.equals(file.checksum("SHA-256"))) {
            return archive;
        }
        file.deleteIfExists();
        // Under another name until it is complete and verified
        JkPathFile part = JkPathFile.of(archive.resolveSibling(archive.getFileName() + ".part")).deleteIfExists();
        part.fetchContentFrom(URL);
        String actual = part.checksum("SHA-256");
        if (!SHA_256.equals(actual)) {
            part.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + SHA_256 + " for " + URL + " but got " + actual);
        }
        part.move(archive);
        return archive;
    }
}
