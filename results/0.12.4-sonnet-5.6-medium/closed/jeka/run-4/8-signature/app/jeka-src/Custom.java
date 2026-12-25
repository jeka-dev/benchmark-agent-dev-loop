import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Adds to the build the 'Genre' enum (see GenreGenerator), and the 'book*' icons of Bootstrap Icons along with an
 * index of their names. Once the jar is created, signs the list of its libraries (see LibrarySigner).
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Runs after the creation of the jar, each time it is built
        projectKBean.project.pack.actions.append("sign-libraries", () -> LibrarySigner.sign(
                projectKBean.project.artifactLocator.getMainArtifactPath().toAbsolutePath(),
                getBaseDir().resolve("signing")));
        compilation.addSourceGenerator("genres",
                sourceDir -> GenreGenerator.generate(getBaseDir().resolve("catalog"), sourceDir));
        // Spring Boot serves 'static/icons' at '/icons'
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = downloadIcons();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        try (JkZipTree zip = JkZipTree.of(zipFile)) {
            zip.andMatching("**/book*.svg", "book*.svg").getFiles()
                    .forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir, StandardCopyOption.REPLACE_EXISTING));
        }
        List<String> names = JkPathTree.of(iconsDir).andMatching("*.svg").getFiles().stream()
                .map(icon -> icon.getFileName().toString())
                .sorted()
                .toList();
        if (names.isEmpty()) {
            throw new IllegalStateException("No 'book*.svg' icon found in " + ICONS_URL);
        }
        // The names come from an archive with a known checksum: none of them needs to be escaped
        String json = names.stream().collect(Collectors.joining("\",\"", "[\"", "\"]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** The archive is kept in '.jeka-work', which survives '--clean', but it is checked on each build. */
    private Path downloadIcons() {
        Path file = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons.zip");
        if (Files.exists(file) && ICONS_SHA256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        // Under another name until it is complete and checked
        JkPathFile part = JkPathFile.of(file.resolveSibling("bootstrap-icons.zip.part")).deleteIfExists()
                .fetchContentFrom(ICONS_URL);
        String actual = part.checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            throw new IllegalStateException(
                    "Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL + " but got " + actual);
        }
        part.move(file);
        return file;
    }
}
