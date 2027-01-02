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
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

class Custom extends KBean {

    private static final String ICONS_URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String ICONS_SHA256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        // Once the jar is in its final form
        project.pack.actions.append("sign-library-list", () -> LibraryList.writeAndSign(
                project.artifactLocator.getMainArtifactPath().toAbsolutePath(), getBaseDir().resolve("signing")));
        JkProjectCompilation compilation = project.compilation;
        compilation.addSourceGenerator("genres",
                dir -> GenreSource.generate(getBaseDir().resolve("catalog"), dir));
        Path generatedDir = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedDir);
        // Under 'static', so that Spring Boot serves them at /icons/
        compilation.preCompileActions.insertBefore("embed-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> embedIcons(generatedDir.resolve("static/icons")));
    }

    private void embedIcons(Path iconsDir) {
        Path zipFile = downloadIcons();
        JkPathTree.of(iconsDir).createIfNotExists().deleteContent();   // nothing left from the previous build
        var names = new TreeSet<String>();
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            for (var entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is kept, so an entry can't be written outside of the target directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        Files.copy(content, iconsDir.resolve(name));   // fails if two entries have the same name
                    }
                    names.add(name);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("No book icon found in " + zipFile);
        }
        String json = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
        JkPathFile.of(iconsDir.resolve("index.json")).write(json);
        JkLog.info("%s icons embedded.", names.size());
    }

    /** Downloads the archive once: it is kept in .jeka-work, which survives '--clean'. Checked on each build. */
    private Path downloadIcons() {
        Path file = getBaseDir().resolve(".jeka-work/downloads/" + ICONS_SHA256 + ".zip");
        if (Files.exists(file) && ICONS_SHA256.equals(JkPathFile.of(file).checksum("SHA-256"))) {
            return file;
        }
        // Under another name until it is complete and checked
        JkPathFile part = JkPathFile.of(file.resolveSibling(ICONS_SHA256 + ".part")).deleteIfExists()
                .fetchContentFrom(ICONS_URL);
        String actual = part.checksum("SHA-256");
        if (!ICONS_SHA256.equals(actual)) {
            throw new IllegalStateException(
                    "Expected SHA-256 " + ICONS_SHA256 + " for " + ICONS_URL + " but got " + actual);
        }
        JkPathFile.of(file).deleteIfExists();
        part.move(file);
        return file;
    }
}
