import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;

/**
 * Build step, run by Maven (see pom.xml): downloads an icon archive, verifies it, extracts the
 * book*.svg icons and writes index.json. Any failure exits non-zero, which fails the build.
 *
 * <p>Arguments: archive URL, expected SHA-256, output directory.
 */
public class FetchIcons {

    /** Also guarantees that a name is safe as a file name and needs no escaping in JSON. */
    private static final Pattern ICON_NAME = Pattern.compile("book[A-Za-z0-9_-]*\\.svg");

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expectedSha256 = args[1];
        Path output = Path.of(args[2]);

        // Remove the result of an earlier build first, so that nothing stale gets packaged.
        delete(output);

        byte[] archive = download(url);
        String actualSha256 = sha256(archive);
        if (!actualSha256.equalsIgnoreCase(expectedSha256)) {
            throw new IOException("SHA-256 mismatch for " + url + ": expected " + expectedSha256
                    + " but got " + actualSha256);
        }

        var icons = extract(archive);
        if (icons.isEmpty()) {
            throw new IOException("No book*.svg icon found in " + url);
        }

        Files.createDirectories(output);
        for (var icon : icons.entrySet()) {
            Files.write(output.resolve(icon.getKey()), icon.getValue());
        }
        String index = icons.keySet().stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), index, StandardCharsets.UTF_8);
        System.out.println("Embedded " + icons.size() + " icons into " + output);
    }

    private static byte[] download(URI url) throws IOException, InterruptedException {
        try (var client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                throw new IOException("Download of " + url + " failed with status " + response.statusCode());
            }
            return response.body();
        }
    }

    private static String sha256(byte[] data) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    /** Returns the matching icons by file name, in alphabetical order. */
    private static TreeMap<String, byte[]> extract(byte[] archive) throws IOException {
        var icons = new TreeMap<String, byte[]>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                // Only the file name is used, never the directories inside the archive.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (entry.isDirectory() || !name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!ICON_NAME.matcher(name).matches()) {
                    throw new IOException("Unexpected icon name: " + name);
                }
                if (icons.put(name, zip.readAllBytes()) != null) {
                    throw new IOException("Duplicate icon name: " + name);
                }
            }
        }
        return icons;
    }

    private static void delete(Path directory) throws IOException {
        if (Files.isDirectory(directory)) {
            try (var files = Files.list(directory)) {
                for (Path file : files.toList()) {
                    Files.delete(file);
                }
            }
            Files.delete(directory);
        }
    }
}
