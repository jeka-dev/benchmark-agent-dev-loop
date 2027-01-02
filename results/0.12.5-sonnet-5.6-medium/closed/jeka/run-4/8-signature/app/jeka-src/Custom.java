import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";
    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        // Runs after the creation of the jar, which is the first action
        projectKBean.project.pack.actions.append("sign-library-list", () -> LibraryListSigner.sign(
                projectKBean.project.artifactLocator.getMainArtifactPath().toAbsolutePath(),
                getBaseDir().resolve("signing/key.pem"),
                getBaseDir().resolve("signing/certificate.pem"),
                Objects.requireNonNullElse(System.getenv("SIGNING_PASSWORD"), "library-demo")));
        JkProjectCompilation compilation = projectKBean.project.compilation;
        compilation.addSourceGenerator("genres", sourceDir -> GenreEnumGenerator.generate(
                getBaseDir().resolve("catalog/genres.json"),
                getBaseDir().resolve("catalog/genres.schema.json"),
                sourceDir));
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static' at the root: these files are available under /icons/
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path archive = download();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        TreeMap<String, ZipEntry> icons = new TreeMap<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            zip.stream().filter(entry -> !entry.isDirectory()).forEach(entry -> {
                // Only the file name is kept, so nothing can be written outside the target directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg") && icons.put(name, entry) != null) {
                    throw new IllegalStateException("Several icons named " + name + " in " + ICONS_URL);
                }
            });
            if (icons.isEmpty()) {
                throw new IllegalStateException("No book icon found in " + ICONS_URL);
            }
            for (var icon : icons.entrySet()) {
                try (InputStream content = zip.getInputStream(icon.getValue())) {
                    Files.copy(content, iconsDir.resolve(icon.getKey()));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String index = icons.keySet().stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", icons.size());
    }

    /** Downloads the archive once, and keeps it in '.jeka-work', which survives '--clean'. */
    private Path download() {
        Path archive = getBaseDir().resolve(".jeka-work/downloads/" + ICONS_SHA256 + ".zip");
        if (Files.exists(archive)) {
            checkSha256(archive);
            return archive;
        }
        // Under another name until it is complete and checked
        JkPathFile part = JkPathFile.of(archive.resolveSibling(ICONS_SHA256 + ".part")).fetchContentFrom(ICONS_URL);
        checkSha256(part.get());
        part.move(archive);
        return archive;
    }

    private void checkSha256(Path file) {
        String actual = JkPathFile.of(file).checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            throw new IllegalStateException("Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL
                    + " but " + file + " has " + actual);
        }
    }
}
