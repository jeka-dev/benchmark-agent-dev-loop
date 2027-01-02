import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Custom tasks of the build: the genre enum, the embedded icons and the signed list of libraries. */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        // Runs once the jar is in its final form
        project.pack.actions.append("sign-libraries", () -> LibrarySigner.sign(
                project.artifactLocator.getMainArtifactPath(),
                getBaseDir().resolve("signing/key.pem"),
                getBaseDir().resolve("signing/certificate.pem"),
                Objects.requireNonNullElse(System.getenv("SIGNING_PASSWORD"), "library-demo").toCharArray()));

        JkProjectCompilation compilation = project.compilation;
        compilation.addSourceGenerator("genres", sourceDir -> GenreGenerator.generate(
                getBaseDir().resolve("catalog/genres.json"),
                getBaseDir().resolve("catalog/genres.schema.json"),
                sourceDir));

        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static' at the root of the application
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        try (JkZipTree zip = JkZipTree.of(zipFile)) {
            zip.andMatching("**/book*.svg", "book*.svg").getFiles()
                    .forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir, StandardCopyOption.REPLACE_EXISTING));
        }
        List<String> names = JkPathTree.of(iconsDir).getFiles().stream()
                .map(icon -> icon.getFileName().toString())
                .sorted()
                .toList();
        if (names.isEmpty()) {
            throw new IllegalStateException("No book*.svg icon found in " + ICONS_URL);
        }
        String json = names.stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file once, and checks it on each build. It is kept in '.jeka-work', which survives '--clean'. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        if (Files.exists(file)) {
            checkSha256(file, url, sha256);
            return file;
        }
        // Under another name until it is complete and checked
        JkPathFile part = JkPathFile.of(file.resolveSibling(sha256 + ".part")).fetchContentFrom(url);
        checkSha256(part.get(), url, sha256);
        part.move(file);
        return file;
    }

    private static void checkSha256(Path file, String url, String expected) {
        String actual = JkPathFile.of(file).checksum("SHA-256");
        if (!expected.equals(actual)) {
            throw new IllegalStateException("Expected SHA-256 " + expected + " for " + url + " but got " + actual
                    + " (" + file + ")");
        }
    }
}
