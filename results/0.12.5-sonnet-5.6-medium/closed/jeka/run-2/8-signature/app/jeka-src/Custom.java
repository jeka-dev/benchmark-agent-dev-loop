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
import java.nio.file.StandardCopyOption;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Embeds the book icons (served under /icons), generates the Genre enum, and signs the list of libraries. */
class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    // Also guarantees that a name needs no escaping in JSON, and can't lead outside the target directory
    private static final Pattern ICON_NAME = Pattern.compile("book[A-Za-z0-9._-]*\\.svg");

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        projectKBean.project.pack.actions.append("sign-libraries", () -> LibraryListSigner.sign(
                projectKBean.project.artifactLocator.getMainArtifactPath().toAbsolutePath(),
                getBaseDir().resolve("signing")));
        JkProjectCompilation compilation = projectKBean.project.compilation;
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.addSourceGenerator("genres",
                sourceDir -> GenreGenerator.generate(getBaseDir().resolve("catalog"), sourceDir));
        compilation.layout.addResources(generatedDir);
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = downloadIcons();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!ICON_NAME.matcher(name).matches() || !names.add(name)) {
                    throw new IllegalStateException("Unexpected or duplicate icon name: " + entry.getName());
                }
                try (InputStream content = zip.getInputStream(entry)) {
                    Files.copy(content, iconsDir.resolve(name));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No icon found in " + ICONS_URL);
        }
        String json = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloaded once, in a directory surviving '--clean'. The checksum is verified on each build. */
    private Path downloadIcons() {
        Path file = getBaseDir().resolve(".jeka-work/downloads/bootstrap-icons.zip").toAbsolutePath();
        if (Files.exists(file) && ICONS_SHA256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        JkPathFile part = JkPathFile.of(file.resolveSibling("bootstrap-icons.zip.part")).fetchContentFrom(ICONS_URL);
        String actual = part.checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            throw new IllegalStateException(
                    "Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL + " but got " + actual);
        }
        try {
            Files.move(part.get(), file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return file;
    }
}
