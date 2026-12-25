import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

/**
 * Build task, run by Maven: downloads an icon archive, verifies it, extracts the book*.svg icons
 * and writes index.json listing them.
 *
 * <p>Arguments: URL, expected SHA-256, path of the downloaded archive, output directory.
 */
public class FetchIcons {

    // Also guarantees that a name is a plain file name which needs no escaping in JSON.
    private static final Pattern ICON_NAME = Pattern.compile("book[A-Za-z0-9._-]*\\.svg");

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String sha256 = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // An archive kept from an earlier build is used again only if it still has the right hash.
        if (!Files.exists(archive) || !sha256(archive).equals(sha256)) {
            download(url, sha256, archive);
        }
        extract(archive, output);
    }

    private static void download(URI url, String sha256, Path archive) throws Exception {
        Files.createDirectories(archive.toAbsolutePath().getParent());
        Path part = archive.resolveSibling(archive.getFileName() + ".part");
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(5)).build();
            var response = client.send(request, BodyHandlers.ofFile(part));
            if (response.statusCode() != 200) {
                throw new IOException("Download of " + url + " failed with status " + response.statusCode());
            }
        }
        String actual = sha256(part);
        if (!actual.equals(sha256)) {
            Files.delete(part);
            throw new IOException("SHA-256 mismatch for " + url + ": expected " + sha256 + " but got " + actual);
        }
        Files.move(part, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void extract(Path archive, Path output) throws IOException {
        Files.createDirectories(output);
        // Remove what an earlier build left behind.
        try (var old = Files.newDirectoryStream(output)) {
            for (Path file : old) {
                Files.delete(file);
            }
        }
        var names = new TreeSet<String>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (var entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is used, so an entry cannot be written outside the output directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!ICON_NAME.matcher(name).matches() || !names.add(name)) {
                    throw new IOException("Unexpected or duplicate icon name: " + entry.getName());
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, output.resolve(name));
                }
            }
        }
        if (names.isEmpty()) {
            throw new IOException("No icons found in " + archive);
        }
        String json = names.stream().map(n -> "\"" + n + "\"").collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), json, StandardCharsets.UTF_8);
        System.out.println("Extracted " + names.size() + " icons to " + output);
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }
}
