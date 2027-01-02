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
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Adds to the build the embedded icons, the Genre enum and the signed list of the embedded libraries. */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        projectKBean.project.pack.actions.append("sign-libraries", () -> new LibrariesSigner().sign(
                projectKBean.project.artifactLocator.getMainArtifactPath(),
                getBaseDir().resolve("signing/key.pem"),
                getBaseDir().resolve("signing/certificate.pem"),
                System.getenv().getOrDefault("SIGNING_PASSWORD", "library-demo")));

        Path catalog = getBaseDir().resolve("catalog");
        compilation.addSourceGenerator("genres", sourceDir -> new GenreEnumGenerator().generate(
                catalog.resolve("genres.json"), catalog.resolve("genres.schema.json"), sourceDir));

        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = download();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is kept, so nothing can be written outside the icons directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        Files.copy(content, iconsDir.resolve(name)); // fails on two icons of the same name
                    }
                    names.add(name);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + ICONS_URL);
        }
        String json = names.stream()
                .map(name -> '"' + name.replace("\\", "\\\\").replace("\"", "\\\"") + '"')
                .collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** The zip is kept in .jeka-work, which survives '--clean', and its checksum is verified on each build. */
    private Path download() {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + ICONS_SHA256 + ".zip");
        if (Files.exists(file) && ICONS_SHA256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        JkPathFile part = JkPathFile.of(file.resolveSibling(ICONS_SHA256 + ".part")).deleteIfExists()
                .fetchContentFrom(ICONS_URL);
        String actual = part.checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            part.deleteIfExists();
            throw new IllegalStateException(
                    "Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL + " but got " + actual);
        }
        JkPathFile.of(file).deleteIfExists();
        part.move(file);
        return file;
    }
}
