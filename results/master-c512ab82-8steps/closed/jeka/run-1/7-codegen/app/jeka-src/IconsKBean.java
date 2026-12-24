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

@JkDoc("Embeds the book icons of Bootstrap Icons in the jar, with an index of their names. Spring Boot serves them at /icons/.")
class IconsKBean extends KBean {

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

    private void embedIcons(Path iconsDir) {
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(download())) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        JkPathFile.of(iconsDir.resolve("index.json")).write(names.stream()
                .map(name -> '"' + name + '"')
                .collect(Collectors.joining(",", "[", "]")));
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the archive once, and keeps it in .jeka-work. Its checksum is verified on each build. */
    private Path download() {
        JkPathFile archive = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons.zip"));
        if (!archive.exists() || !SHA_256.equals(archive.checksum("SHA-256"))) {
            archive.deleteIfExists().fetchContentFrom(URL);
            String actual = archive.checksum("SHA-256");
            if (!SHA_256.equals(actual)) {
                throw new IllegalStateException("Expected SHA-256 " + SHA_256 + " for " + URL + " but got " + actual);
            }
        }
        return archive.get();
    }
}
