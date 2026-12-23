import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Embeds in the application the book icons of Bootstrap Icons, downloaded at build time, and an index of their names.
 * Spring Boot serves them at /icons/, as they are generated in the 'static' resource directory.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;

        // In jeka-output. Absolute: a relative path is resolved against the base directory
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        try (JkZipTree zip = JkZipTree.of(download(ICONS_URL, ICONS_SHA256))) {
            for (Path icon : zip.andMatching("**/book*.svg").getFiles()) {
                Files.copy(icon, iconsDir.resolve(icon.getFileName().toString()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot extract the icons", e);
        }
        List<String> names = JkPathTree.of(iconsDir).getFiles().stream()
                .map(icon -> icon.getFileName().toString())
                .sorted()
                .toList();
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        String json = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads a file once: it is kept in .jeka-work, which survives '--clean'. Its checksum is checked every time. */
    private Path download(String url, String sha256) {
        JkPathFile file = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + sha256));
        if (file.exists() && sha256.equals(file.checksum("SHA-256"))) {
            return file.get();
        }
        JkLog.info("Downloading %s", url);
        file.fetchContentFrom(url);
        String actual = file.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            file.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        return file.get();
    }

}
