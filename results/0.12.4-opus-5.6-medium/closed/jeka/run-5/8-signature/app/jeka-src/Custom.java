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
 * Generates the Genre enum, embeds the book icons of Bootstrap Icons in the jar with an index of their names, and signs
 * the list of the libraries of the jar.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        JkProjectCompilation compilation = project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static' at the root of the application
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));

        Path catalog = getBaseDir().resolve("catalog");
        GenreGenerator genres = new GenreGenerator(catalog.resolve("genres.json"), catalog.resolve("genres.schema.json"));
        compilation.addSourceGenerator("genres", genres::generate);

        project.pack.actions.append("sign-libraries", () -> signLibraries(project.artifactLocator.getMainArtifactPath()));
    }

    private void signLibraries(Path jar) {
        Path signing = getBaseDir().resolve("signing");
        String password = System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo");
        new LibrariesSigner(signing.resolve("key.pem"), signing.resolve("certificate.pem"), password).writeSignedList(jar);
        JkLog.info("Libraries listed and signed in libraries.json and libraries.json.p7s.");
    }

    private void embedIcons(Path iconsDir) {
        Path archive = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        List<String> names;
        try (JkZipTree zip = JkZipTree.of(archive)) {
            List<Path> icons = zip.andMatching("**/book*.svg", "book*.svg").getFiles();
            icons.forEach(icon -> JkPathFile.of(icon).copyToDir(iconsDir));
            names = icons.stream().map(icon -> icon.getFileName().toString()).sorted().toList();
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        // The names of the icons have no character to escape in JSON
        String json = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file, unless a previous build left a valid copy in .jeka-work, which survives '--clean'. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        if (JkPathFile.of(file).exists() && sha256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        JkPathFile.of(file).deleteIfExists();
        // Under another name until it is complete and checked
        JkPathFile part = JkPathFile.of(file.resolveSibling(sha256 + ".part")).fetchContentFrom(url);
        String actual = part.checksum("SHA-256");
        if (!sha256.equals(actual)) {
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        part.move(file);
        return file;
    }
}
