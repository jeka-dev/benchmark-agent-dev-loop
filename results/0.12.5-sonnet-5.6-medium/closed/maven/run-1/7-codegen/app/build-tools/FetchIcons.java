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
import java.util.zip.ZipFile;

/**
 * Build task, run by Maven (see pom.xml): downloads the icon archive, checks its SHA-256,
 * extracts the book*.svg icons and writes index.json.
 *
 * Arguments: url, expected SHA-256, download directory, output directory.
 */
public class FetchIcons {

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expectedHash = args[1];
        Path downloads = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Nothing from an earlier build may end up in the jar, even if this one fails
        clear(output);
        Path archive = fetch(url, expectedHash, downloads);
        Files.createDirectories(output);

        var names = new TreeSet<String>();
        try (var zip = new ZipFile(archive.toFile())) {
            for (var entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is kept, so no entry can be written outside the output directory
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                // Also guarantees that the name needs no escaping in JSON
                if (!name.matches("[A-Za-z0-9._-]+") || !names.add(name)) {
                    throw new IOException("Unexpected or duplicate icon name: " + entry.getName());
                }
                try (var in = zip.getInputStream(entry)) {
                    Files.copy(in, output.resolve(name));
                }
            }
        }
        if (names.isEmpty()) {
            throw new IOException("No book*.svg icon found in " + url);
        }

        String index = names.stream().map(n -> "\"" + n + "\"").collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), index);
        System.out.println("Embedded " + names.size() + " icons");
    }

    /** Returns the verified archive, reusing an earlier download if its hash is right. */
    private static Path fetch(URI url, String expectedHash, Path directory)
            throws IOException, InterruptedException, NoSuchAlgorithmException {
        Files.createDirectories(directory);
        Path archive = directory.resolve("icons.zip");
        if (Files.exists(archive) && sha256(archive).equals(expectedHash)) {
            return archive;
        }

        Path partial = directory.resolve("icons.zip.part");
        try (var client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(5)).build();
            int status = client.send(request, HttpResponse.BodyHandlers.ofFile(partial)).statusCode();
            if (status != 200) {
                throw new IOException("Download of " + url + " failed with status " + status);
            }
        }
        String actualHash = sha256(partial);
        if (!actualHash.equals(expectedHash)) {
            throw new IOException("SHA-256 mismatch for " + url
                    + ": expected " + expectedHash + " but got " + actualHash);
        }
        return Files.move(partial, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        var digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
        return HexFormat.of().formatHex(digest);
    }

    /** Deletes the files of the output directory, which has no subdirectories. */
    private static void clear(Path directory) throws IOException {
        if (Files.isDirectory(directory)) {
            try (var files = Files.list(directory)) {
                for (Path file : files.toList()) {
                    Files.delete(file);
                }
            }
        }
    }
}
