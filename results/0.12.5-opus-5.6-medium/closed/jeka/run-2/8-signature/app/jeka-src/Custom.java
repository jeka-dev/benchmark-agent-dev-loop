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
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Generates the Genre enum from the catalog, and embeds the book icons of Bootstrap Icons, with an index of their names,
 * in the jar. Once the jar is created, writes and signs the list of the libraries it embeds.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        compilation.addSourceGenerator("genres", this::generateGenres);

        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static' at the root of the application
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));

        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-libraries",
                () -> signLibraries(project.artifactLocator.getMainArtifactPath()));
    }

    private void generateGenres(Path sourceDir) {
        int count = new GenreGenerator(getBaseDir().resolve("catalog")).generate(sourceDir);
        JkLog.info("%s genres generated.", count);
    }

    private void signLibraries(Path jar) {
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        int count = new LibrariesSigner(getBaseDir().resolve("signing"), password).listAndSign(jar);
        JkLog.info("%s libraries listed and signed.", count);
    }

    private void embedIcons(Path iconsDir) {
        Path archive = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(archive)) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir, StandardCopyOption.REPLACE_EXISTING));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        String index = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file once: it is kept in .jeka-work, which survives '--clean'. It is checked on each build. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        JkPathFile cached = JkPathFile.of(file);
        if (!cached.exists() || !sha256.equals(cached.checksum("SHA-256"))) {
            // Under another name until it is complete and checked
            JkPathFile part = JkPathFile.of(file.resolveSibling(sha256 + ".part")).fetchContentFrom(url);
            String actual = part.checksum("SHA-256");
            if (!sha256.equals(actual)) {
                throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
            }
            part.move(file, StandardCopyOption.REPLACE_EXISTING);
        }
        return file;
    }
}
