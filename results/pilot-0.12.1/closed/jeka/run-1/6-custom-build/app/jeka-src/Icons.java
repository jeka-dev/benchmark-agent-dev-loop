import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

@JkDoc("Embeds the book icons of Bootstrap Icons, and an index of their names, in the resources of the project.")
class Icons extends KBean {

    private static final String VERSION = "1.11.3";

    private static final String URL = "https://github.com/twbs/icons/releases/download/v" + VERSION
            + "/bootstrap-icons-" + VERSION + ".zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);

        // Spring Boot serves the content of 'static' at the root path
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        JkPathTree icons = JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
        try (JkZipTree zip = JkZipTree.of(downloadArchive())) {
            zip.goTo("bootstrap-icons-" + VERSION).andMatching("book*.svg").copyTo(iconsDir);
        }
        List<String> names = icons.getFiles().stream().map(file -> file.getFileName().toString()).sorted().toList();
        JkPathFile.of(iconsDir.resolve("index.json")).write(names.stream()
                .map(name -> '"' + name + '"')
                .collect(Collectors.joining(",", "[", "]")));
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the archive once: it is kept in .jeka-work, which survives '--clean', and checked on each build. */
    private Path downloadArchive() {
        JkPathFile archive = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-" + VERSION + ".zip"));
        if (archive.exists() && SHA_256.equals(archive.checksum("SHA-256"))) {
            return archive.get();
        }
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
