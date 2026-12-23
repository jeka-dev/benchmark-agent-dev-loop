import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.project.JkProjectPackaging;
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
 * Custom tasks of the build: embeds the book icons of Bootstrap Icons in the jar, with an index (Spring Boot serves them
 * at /icons/), generates the Genre enum from the catalog, and signs the list of the libraries embedded in the jar.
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
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));

        GenreGenerator genres = new GenreGenerator(
                getBaseDir().resolve("catalog/genres.json"), getBaseDir().resolve("catalog/genres.schema.json"));
        compilation.addSourceGenerator("genres", genres::generate);

        JkProject project = projectKBean.project;
        project.pack.actions.insertAfter("sign-libraries", JkProjectPackaging.CREATE_JAR_ACTION,
                () -> librarySigner().sign(project.artifactLocator.getMainArtifactPath()));
    }

    private LibrarySigner librarySigner() {
        String password = System.getenv("SIGNING_PASSWORD");
        return new LibrarySigner(
                getBaseDir().resolve("signing/key.pem"),
                getBaseDir().resolve("signing/certificate.pem"),
                password == null ? "library-demo" : password);
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent(); // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(zipFile)) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir, StandardCopyOption.REPLACE_EXISTING));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        String json = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file once, in .jeka-work which survives '--clean'. Its checksum is verified on each build. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        if (Files.exists(file) && sha256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        Path part = file.resolveSibling(sha256 + ".part");
        String actual = JkPathFile.of(part).fetchContentFrom(url).checksum("SHA-256");
        try {
            if (!sha256.equals(actual)) {
                Files.delete(part);
                throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
            }
            return Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
