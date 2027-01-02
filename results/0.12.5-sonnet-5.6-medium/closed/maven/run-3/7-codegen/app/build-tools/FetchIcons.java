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
import java.time.Duration;
import java.util.HexFormat;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;

/**
 * Build task, run by Maven: downloads an icon archive, checks its SHA-256, extracts the book icons
 * and lists them in index.json.
 *
 * <p>Arguments: archive URL, expected SHA-256, output directory.
 */
public class FetchIcons {

    /** Also keeps out anything that would need escaping in JSON or could leave the output directory. */
    private static final Pattern ICON_NAME = Pattern.compile("book[A-Za-z0-9._-]*\\.svg");

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expectedSha256 = args[1];
        Path output = Path.of(args[2]);

        byte[] archive = download(url);
        String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(archive));
        if (!sha256.equalsIgnoreCase(expectedSha256)) {
            throw new IllegalStateException(
                    "SHA-256 mismatch for " + url + ": expected " + expectedSha256 + " but got " + sha256);
        }

        var icons = new TreeMap<String, byte[]>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (entry.isDirectory() || !ICON_NAME.matcher(name).matches()) {
                    continue;
                }
                if (icons.put(name, zip.readAllBytes()) != null) {
                    throw new IllegalStateException("The archive holds two icons named " + name);
                }
            }
        }
        if (icons.isEmpty()) {
            throw new IllegalStateException("No book icons found in " + url);
        }

        write(output, icons);
        System.out.println("Extracted " + icons.size() + " icons to " + output);
    }

    private static byte[] download(URI url) throws IOException, InterruptedException {
        try (var client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .proxy(java.net.ProxySelector.getDefault())
                .build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode() + " downloading " + url);
            }
            return response.body();
        }
    }

    private static void write(Path output, TreeMap<String, byte[]> icons) throws IOException {
        Files.createDirectories(output);
        // Clear out files left by an earlier build, so the directory matches index.json.
        try (var old = Files.newDirectoryStream(output)) {
            for (Path file : old) {
                Files.delete(file);
            }
        }
        for (var icon : icons.entrySet()) {
            Files.write(output.resolve(icon.getKey()), icon.getValue());
        }
        String index = icons.keySet().stream()
                .map(name -> '"' + name + '"')
                .collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), index, StandardCharsets.UTF_8);
    }
}
