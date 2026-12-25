import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Build task, run by Maven: downloads an icon archive, checks its SHA-256, extracts the book*.svg
 * files unchanged and lists them in index.json. Any failure exits non-zero, which fails the build.
 *
 * <p>Arguments: archive URL, expected SHA-256, where to keep the archive, output directory.
 */
public class FetchIcons {

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String sha256 = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // An archive left by an earlier build is reused only if it still has the expected content.
        if (!Files.exists(archive) || !sha256(archive).equals(sha256)) {
            download(url, sha256, archive);
        }
        extract(archive, output);
    }

    private static void download(URI url, String expected, Path archive) throws Exception {
        Files.createDirectories(archive.getParent());
        Path part = archive.resolveSibling(archive.getFileName() + ".part");
        System.out.println("Downloading " + url);
        try (var client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            int status = client.send(request, HttpResponse.BodyHandlers.ofFile(part)).statusCode();
            if (status != 200) {
                throw new IOException("Download failed with HTTP status " + status + ": " + url);
            }
        }
        String actual = sha256(part);
        if (!actual.equals(expected)) {
            Files.delete(part);
            throw new IOException("SHA-256 mismatch for " + url + ": expected " + expected + ", got " + actual);
        }
        Files.move(part, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        var digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file)));
    }

    private static void extract(Path archive, Path output) throws IOException {
        Files.createDirectories(output);
        // Remove what an earlier build extracted, so that nothing stale gets packaged.
        try (var old = Files.newDirectoryStream(output)) {
            for (Path file : old) {
                Files.delete(file);
            }
        }

        var names = new TreeSet<String>();
        try (var zip = new ZipInputStream(Files.newInputStream(archive))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                // Only the file name is used, so an entry cannot be written outside the output directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!entry.isDirectory() && name.startsWith("book") && name.endsWith(".svg")) {
                    if (!names.add(name)) {
                        throw new IOException("Two icons in the archive are named " + name);
                    }
                    Files.copy(zip, output.resolve(name));
                }
            }
        }
        if (names.isEmpty()) {
            throw new IOException("No book*.svg icon in " + archive);
        }

        String json = names.stream()
                .map(name -> "\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), json);
        System.out.println("Extracted " + names.size() + " icons to " + output);
    }
}
