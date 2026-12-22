import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.project.JkProjectCompilation;
import dev.jeka.core.api.system.JkLocator;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@JkDoc("Embeds the book icons of Bootstrap Icons in the application, under /icons.\n" +
        "They are fetched on each compilation of the project, before its resources are processed.")
class Icons extends KBean {

    private static final String URL =
            "https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip";

    private static final String SHA_256 = "100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f";

    // Spring Boot serves the content of 'static' at the root of the application
    private static final String ICONS_PATH = "static/icons";

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        JkProjectCompilation compilation = projectKBean.project.compilation;
        compilation.layout.addResources(
                JkLocator.OUTPUT_PATH + "/" + compilation.layout.getGeneratedResourceDir());
        compilation.preCompileActions.insertBefore("fetch-icons", JkProjectCompilation.RESOURCES_PROCESS_ACTION,
                () -> generate(compilation.layout.resolveGeneratedResourceDir().resolve(ICONS_PATH)));
    }

    private void generate(Path iconsDir) {
        try {
            Path archive = verifiedArchive();
            JkPathTree.of(iconsDir).createIfNotExists().deleteContent();
            TreeSet<String> names = extractIcons(archive, iconsDir);
            String index = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
            Files.writeString(iconsDir.resolve("index.json"), index);
            JkLog.info("%s icons generated in %s", names.size(), iconsDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't generate the icons from " + URL + ": " + e, e);
        }
    }

    /** Returns the archive, downloaded unless a copy with the expected checksum is already in .jeka-work. */
    private Path verifiedArchive() throws IOException {
        Path archive = getBaseDir().resolve(JkLocator.JEKA_WORK_PATH).resolve("icons/bootstrap-icons.zip");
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
                throw new IllegalStateException(
                        "Wrong SHA-256 for " + URL + ": expected " + SHA_256 + " but was " + actual);
            }
            return Files.move(download, archive, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(download);
        }
    }

    private static void download(Path target) throws IOException {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofMinutes(2)).build();
        try {
            int status = client.send(request, HttpResponse.BodyHandlers.ofFile(target)).statusCode();
            if (status != 200) {
                throw new IOException("HTTP status " + status);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download interrupted", e);
        }
    }

    private static String sha256(Path file) {
        return JkPathFile.of(file).checksum("SHA-256");
    }

    /** Extracts the files named book*.svg, and returns their names in alphabetical order. */
    private static TreeSet<String> extractIcons(Path archive, Path targetDir) throws IOException {
        TreeSet<String> names = new TreeSet<>();
        try (InputStream in = Files.newInputStream(archive); ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    Files.copy(zip, targetDir.resolve(name));
                    names.add(name);
                }
            }
        }
        return names;
    }

}
