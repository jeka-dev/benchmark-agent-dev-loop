import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Embeds the book icons of Bootstrap Icons in the application, along with an index of their names. They are generated in
 * jeka-output, in a 'static' resource folder that Spring Boot serves at '/icons/'.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedDir.resolve("static/icons")));
    }

    private void generateIcons(Path iconsDir) {
        Path archive = download(ICONS_URL, ICONS_SHA_256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();

        List<String> names = new ArrayList<>();
        try (JkZipTree zip = JkZipTree.of(archive)) {
            for (Path icon : zip.andMatching("**/book*.svg").getFiles()) {
                String name = icon.getFileName().toString();
                Files.copy(icon, iconsDir.resolve(name));
                names.add(name);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }

        String index = names.stream().sorted()
                .map(name -> '"' + name + '"')
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads a file once: it is kept in .jeka-work, and its checksum is verified on each build. */
    private Path download(String url, String sha256) {
        JkPathFile cached = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + sha256));
        if (cached.exists() && sha256.equals(cached.checksum("SHA-256"))) {
            return cached.get();
        }
        // Moved into place once verified, so that a failed download doesn't break the next build
        JkPathFile downloaded = JkPathFile.of(cached.get().resolveSibling(sha256 + ".part"));
        try {
            downloaded.fetchContentFrom(url);
            String actual = downloaded.checksum("SHA-256");
            if (!sha256.equals(actual)) {
                throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
            }
            downloaded.move(cached.get(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            downloaded.deleteIfExists();
        }
        return cached.get();
    }

}
