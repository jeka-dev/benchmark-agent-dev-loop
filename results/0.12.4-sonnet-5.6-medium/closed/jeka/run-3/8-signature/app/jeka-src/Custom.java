import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProject;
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
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Embeds the 'book' icons of Bootstrap Icons, with their index, in the jar, and generates the 'Genre' enum from
 * the catalog. Once the jar is created, signs the list of the libraries it embeds.
 */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        project.pack.actions.append("sign-libraries", () -> LibraryListSigner.sign(
                project.artifactLocator.getMainArtifactPath(),
                getBaseDir().resolve("signing/key.pem"),
                getBaseDir().resolve("signing/certificate.pem"),
                Objects.requireNonNullElse(System.getenv("SIGNING_PASSWORD"), "library-demo")));
        JkProjectCompilation compilation = project.compilation;
        compilation.addSourceGenerator("genres", sourceDir -> GenreEnumGenerator.generate(
                getBaseDir().resolve("catalog/genres.json"),
                getBaseDir().resolve("catalog/genres.schema.json"),
                sourceDir));
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // 'static' makes Spring Boot serve the files, here under /icons/
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = download(ICONS_URL, ICONS_SHA256);
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        var names = new TreeSet<String>();
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            for (ZipEntry entry : zip.stream().filter(entry -> !entry.isDirectory()).toList()) {
                // Only the file name is kept, so an entry can't be written outside the target directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!names.add(name)) {
                    throw new IllegalStateException("Several icons named " + name + " in " + ICONS_URL);
                }
                try (InputStream content = zip.getInputStream(entry)) {
                    Files.copy(content, iconsDir.resolve(name));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        // The names come from a zip whose checksum is verified, and need no JSON escaping
        String index = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(index);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the file once, keeping it in .jeka-work, and checks its checksum on each build. */
    private Path download(String url, String sha256) {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + sha256);
        Path part = file.resolveSibling(sha256 + ".part");
        boolean cached = Files.exists(file);
        Path candidate = cached ? file : part;
        if (!cached) {
            JkPathFile.of(part).deleteIfExists().fetchContentFrom(url);
        }
        String actual = JkPathFile.of(candidate).checksum("SHA-256");
        if (!sha256.equals(actual)) {
            JkPathFile.of(candidate).deleteIfExists();
            throw new IllegalStateException("Expected SHA-256 " + sha256 + " for " + url + " but got " + actual);
        }
        if (!cached) {
            JkPathFile.of(part).move(file, StandardCopyOption.ATOMIC_MOVE);
        }
        return file;
    }
}
