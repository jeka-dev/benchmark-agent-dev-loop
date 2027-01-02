import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Custom tasks of the build:
 * - generates the Genre enum from catalog/genres.json
 * - embeds the Bootstrap icons of books in the jar, where Spring Boot serves them at /icons/
 * - writes and signs the list of the libraries embedded in the jar
 *
 * The @JkDep libraries are for the build only: they are not in the jar.
 */
@JkDep("com.networknt:json-schema-validator:3.0.9")
@JkDep("org.bouncycastle:bcpkix-jdk18on:1.87")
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
                () -> embedIcons(generatedDir.resolve("static/icons")));

        LibrariesSigner signer = new LibrariesSigner(getBaseDir().resolve("signing"));
        project.pack.actions.append("sign-libraries",
                () -> signer.sign(project.artifactLocator.getMainArtifactPath()));
    }

    private void embedIcons(Path iconsDir) {
        Path archive = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent(); // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(archive)) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        // These names need no JSON escaping
        String json = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file, unless a previous build did: it is kept in .jeka-work, which survives '--clean'. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        if (Files.exists(file) && sha256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        JkPathFile.of(file).deleteIfExists();
        // Under another name until it is complete and checked
        JkPathFile part = JkPathFile.of(file.resolveSibling(sha256 + ".part")).fetchContentFrom(url);
        String actual = part.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            part.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        part.move(file);
        return file;
    }
}
