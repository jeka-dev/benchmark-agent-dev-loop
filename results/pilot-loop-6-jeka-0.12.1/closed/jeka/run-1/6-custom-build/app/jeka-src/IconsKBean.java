import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Collections;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProject;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, which serves them under /icons.")
class IconsKBean extends KBean {

    private static final String URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    /** Relative to the generated resources. Spring Boot serves the content of 'static'. */
    private static final String ICONS_DIR = "static/icons";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProject project = projectKBean.project;
        JkProjectCompilation compilation = project.compilation;
        Path generatedResources = compilation.layout.resolveGeneratedResourceDir().toAbsolutePath();
        compilation.layout.addResources(generatedResources);
        compilation.preCompileActions.insertBefore("generate-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generateIcons(generatedResources.resolve(ICONS_DIR)));
    }

    private void generateIcons(Path iconsDir) {
        try {
            Path archive = fetchArchive();
            JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
            SortedSet<String> names = extractIcons(archive, iconsDir);
            String index = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
            Files.writeString(iconsDir.resolve("index.json"), index);
            JkLog.info("%s icons generated in %s", names.size(), iconsDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't generate the icons from " + URL, e);
        }
    }

    /**
     * Returns the verified archive. It is kept in .jeka-work, which survives '--clean', to not download it for each
     * build. Its checksum is verified every time.
     */
    private Path fetchArchive() throws IOException {
        Path archive = getBaseDir().resolve(".jeka-work/icons/" + SHA_256 + ".zip");
        if (Files.exists(archive) && SHA_256.equals(sha256(archive))) {
            return archive;
        }
        Files.createDirectories(archive.getParent());
        Path download = Files.createTempFile(archive.getParent(), "download", ".zip");
        try {
            JkLog.info("Download %s", URL);
            download(download);
            String actual = sha256(download);
            if (!SHA_256.equals(actual)) {
                throw new IllegalStateException("Checksum mismatch for %s: expected SHA-256 %s but was %s"
                        .formatted(URL, SHA_256, actual));
            }
            return Files.move(download, archive, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(download);
        }
    }

    private static void download(Path target) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofMinutes(2)).build();
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            int status = client.send(request, HttpResponse.BodyHandlers.ofFile(target)).statusCode();
            if (status != 200) {
                throw new IOException("Download of " + URL + " failed with HTTP status " + status);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download of " + URL + " interrupted", e);
        }
    }

    private static String sha256(Path file) {
        return JkPathFile.of(file).checksum("SHA-256");
    }

    /** Extracts the icons without their parent directory, and returns their names. */
    private static SortedSet<String> extractIcons(Path archive, Path targetDir) throws IOException {
        SortedSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    Files.copy(zip.getInputStream(entry), targetDir.resolve(name));
                    names.add(name);
                }
            }
        }
        return names;
    }

}
