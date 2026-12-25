import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.file.JkZipTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Generates the Genre enum, embeds the icons of books from Bootstrap Icons, served at /icons/, and signs the list of the
 * libraries of the jar.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        JkProjectCompilation compilation = project.compilation;
        compilation.addSourceGenerator("genres",
                dir -> new GenreGenerator(getBaseDir().resolve("catalog")).generate(dir));

        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));

        project.pack.actions.append("sign-libraries", () -> new LibrariesSigner(getBaseDir().resolve("signing"))
                .sign(project.artifactLocator.getMainArtifactPath()));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(zipFile)) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        JkPathFile.of(iconsDir.resolve("index.json")).write(names.stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]")));
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file unless a previous build did. The checksum is verified on each build. */
    private Path download(String url, String sha256) {
        JkPathFile file = JkPathFile.of(getBaseDir().resolve(".jeka-work/downloads/" + sha256 + ".zip"));
        if (file.exists() && sha256.equals(file.checksum("SHA-256"))) {
            return file.get();
        }
        file.deleteIfExists();
        // Under another name until it is complete and verified
        JkPathFile part = JkPathFile.of(file.get().resolveSibling(sha256 + ".part")).deleteIfExists()
                .fetchContentFrom(url);
        String actual = part.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            part.deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        part.move(file.get());
        return file.get();
    }
}
