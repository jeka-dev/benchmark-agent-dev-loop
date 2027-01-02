import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Build step: downloads an icon archive, checks its SHA-256, extracts the book*.svg icons and writes index.json.
 * Any failure exits non-zero, which fails the build.
 *
 * <p>Usage: java FetchIcons.java &lt;url&gt; &lt;sha256&gt; &lt;cached zip&gt; &lt;output directory&gt;
 */
public class FetchIcons {

    // Restricting the characters also means the names need no escaping in JSON.
    private static final Pattern ICON_NAME = Pattern.compile("book[A-Za-z0-9._-]*\\.svg");

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String sha256 = args[1];
        Path zip = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Remove what an earlier build left, so that nothing stale or unverified gets packaged.
        clear(output);

        // A copy kept from an earlier build is reused only if its checksum is right.
        if (!Files.exists(zip) || !sha256(zip).equalsIgnoreCase(sha256)) {
            download(url, zip);
            String actual = sha256(zip);
            if (!actual.equalsIgnoreCase(sha256)) {
                Files.delete(zip);
                throw new IllegalStateException(
                        "SHA-256 mismatch for " + url + ": expected " + sha256 + " but got " + actual);
            }
        }

        Set<String> names = extract(zip, output);
        if (names.isEmpty()) {
            throw new IllegalStateException("No book*.svg icons in " + url);
        }
        String json = names.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), json, StandardCharsets.UTF_8);
        System.out.println("Embedded " + names.size() + " icons");
    }

    private static void download(URI url, Path target) throws IOException, InterruptedException {
        Files.createDirectories(target.toAbsolutePath().getParent());
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            Path partial = target.resolveSibling(target.getFileName() + ".part");
            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial));
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode() + " downloading " + url);
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file)));
    }

    private static void clear(Path directory) throws IOException {
        Files.createDirectories(directory);
        try (var files = Files.list(directory)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
    }

    /** Returns the names of the extracted icons, sorted. Directories inside the archive are flattened away. */
    private static Set<String> extract(Path zip, Path output) throws IOException {
        Set<String> names = new TreeSet<>();
        try (ZipInputStream entries = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!entry.isDirectory() && ICON_NAME.matcher(name).matches()) {
                    if (!names.add(name)) {
                        throw new IllegalStateException("Two icons are named " + name);
                    }
                    Files.copy(entries, output.resolve(name));
                }
            }
        }
        return names;
    }
}
