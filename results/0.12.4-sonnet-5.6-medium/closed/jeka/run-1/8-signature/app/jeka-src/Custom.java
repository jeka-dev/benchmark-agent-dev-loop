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
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    private final GenreEnumGenerator genreEnumGenerator = new GenreEnumGenerator();

    private final LibraryListSigner libraryListSigner = new LibraryListSigner();

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        // Runs after the creation of the bootable jar
        projectKBean.project.pack.actions.append("sign-library-list",
                () -> signLibraryList(projectKBean.project.artifactLocator.getMainArtifactPath()));
        JkProjectCompilation compilation = projectKBean.project.compilation;
        compilation.addSourceGenerator("genres", sourceDir -> genreEnumGenerator.generate(
                getBaseDir().resolve("catalog/genres.json"),
                getBaseDir().resolve("catalog/genres.schema.json"),
                sourceDir));
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Spring Boot serves the content of 'static' at the root of the application
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void signLibraryList(Path jar) {
        libraryListSigner.sign(
                jar,
                getBaseDir().resolve("signing/key.pem"),
                getBaseDir().resolve("signing/certificate.pem"),
                Objects.requireNonNullElse(System.getenv("SIGNING_PASSWORD"), "library-demo"));
    }

    private void embedIcons(Path iconsDir) {
        Path zip = downloadIcons();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        TreeSet<String> names = extractBookIcons(zip, iconsDir);
        String json = names.stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the zip once, into '.jeka-work' which survives '--clean'. Its checksum is verified on each build. */
    private Path downloadIcons() {
        Path zip = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons-1.11.3.zip");
        if (!Files.exists(zip)) {
            JkPathFile.of(zip).fetchContentFrom(ICONS_URL);
        }
        String actual = JkPathFile.of(zip).checksum("SHA-256");
        if (!ICONS_SHA_256.equals(actual)) {
            JkPathFile.of(zip).deleteIfExists();   // so that the next build downloads it again
            throw new IllegalStateException(
                    "Expected SHA-256 " + ICONS_SHA_256 + " for " + ICONS_URL + " but got " + actual);
        }
        return zip;
    }

    /** Copies the 'book*.svg' entries of any directory of the zip directly into the target directory. */
    private TreeSet<String> extractBookIcons(Path zip, Path targetDir) {
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zipFile = new ZipFile(zip.toFile())) {
            List<? extends ZipEntry> entries = zipFile.stream().filter(entry -> !entry.isDirectory()).toList();
            for (ZipEntry entry : entries) {
                // Only the file name is used, so an entry can't be written outside the target directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!names.add(name)) {
                    throw new IllegalStateException("Several icons named " + name + " in " + zip);
                }
                try (InputStream content = zipFile.getInputStream(entry)) {
                    Files.copy(content, targetDir.resolve(name));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + zip);
        }
        return names;
    }
}
