import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProject;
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
import java.util.List;
import java.util.stream.Collectors;

/**
 * Generates the enum Genre from catalog/genres.json, embeds the book icons of Bootstrap Icons in the jar, which the
 * application serves at /icons/, and writes the signed list of the embedded libraries next to the jar.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        JkProjectCompilation compilation = project.compilation;
        compilation.addSourceGenerator("genres", new GenreGenerator(getBaseDir().resolve("catalog"))::generate);

        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons"))); // Spring Boot serves the content of 'static'

        LibraryListSigner signer = new LibraryListSigner(getBaseDir().resolve("signing"));
        project.pack.actions.append("sign-library-list",
                () -> signer.writeSignedList(project.artifactLocator.getMainArtifactPath()));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
        try (JkZipTree zip = JkZipTree.of(zipFile)) {
            zip.andMatching("**/book*.svg", "book*.svg").getFiles()
                    .forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir));
        }
        List<String> names = JkPathTree.of(iconsDir).getFiles().stream()
                .map(icon -> icon.getFileName().toString())
                .sorted()
                .toList();
        String json = names.stream().collect(Collectors.joining("\",\"", "[\"", "\"]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Keeps the file in .jeka-work, so that it is downloaded once. Its checksum is verified on each build. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        if (Files.exists(file) && sha256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        JkPathFile part = JkPathFile.of(file.resolveSibling(sha256 + ".part")).fetchContentFrom(url);
        String actual = part.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        try {
            return Files.move(part.get(), file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
