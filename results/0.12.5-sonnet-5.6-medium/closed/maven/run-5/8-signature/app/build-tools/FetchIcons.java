import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

/**
 * Build task, run by Maven (see pom.xml): downloads the icon archive, checks its SHA-256, extracts the
 * book*.svg icons and writes index.json next to them.
 *
 * <p>Arguments: URL, expected SHA-256, path of the downloaded archive, output directory.
 */
public class FetchIcons {

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expected = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Remove earlier output first, so that a failed run leaves no icons behind.
        clear(output);

        // An archive left by an earlier build is reused only if its hash is right.
        if (!Files.exists(archive) || !sha256(archive).equals(expected)) {
            download(url, archive);
            String actual = sha256(archive);
            if (!actual.equals(expected)) {
                Files.delete(archive);
                fail("SHA-256 mismatch for " + url + ": expected " + expected + " but was " + actual);
            }
        }

        var names = new TreeSet<String>();
        try (var zip = new ZipFile(archive.toFile())) {
            for (var entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is kept, so an entry cannot be written outside the output directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.matches("book[A-Za-z0-9._-]*\\.svg")) {
                    try (var in = zip.getInputStream(entry)) {
                        Files.copy(in, output.resolve(name)); // fails on a duplicate name
                    }
                    names.add(name);
                }
            }
        }
        if (names.isEmpty()) {
            fail("No book*.svg icon found in " + url);
        }

        String json = names.stream().map(n -> "\"" + n + "\"").collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), json);
        System.out.println("Extracted " + names.size() + " icons to " + output);
    }

    private static void clear(Path directory) throws IOException {
        Files.createDirectories(directory);
        try (var files = Files.list(directory)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
    }

    private static void download(URI url, Path target) throws IOException, InterruptedException {
        Files.createDirectories(target.getParent());
        try (var client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofFile(target));
            if (response.statusCode() != 200) {
                Files.delete(target);
                fail("Download of " + url + " failed with status " + response.statusCode());
            }
        }
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
