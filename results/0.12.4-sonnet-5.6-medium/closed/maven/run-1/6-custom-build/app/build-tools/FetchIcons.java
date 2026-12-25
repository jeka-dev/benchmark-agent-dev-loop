import java.io.IOException;
import java.io.InputStream;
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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Build step, run by Maven (see pom.xml): downloads the icon archive, checks its SHA-256,
 * extracts the book*.svg icons and writes their index.json.
 *
 * <p>Arguments: URL, expected SHA-256, where to keep the archive, output directory.
 */
public class FetchIcons {

    // Names are limited to these characters, so they need no escaping in JSON or in a path.
    private static final Pattern ICON_NAME = Pattern.compile("book[A-Za-z0-9._-]*\\.svg");

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expected = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Remove earlier output first, so that a failed run leaves no icons behind.
        clear(output);

        // An archive kept from an earlier build is reused only if its checksum still matches.
        if (!Files.exists(archive) || !sha256(archive).equals(expected)) {
            download(url, archive, expected);
        }
        extract(archive, output);
    }

    private static void download(URI url, Path archive, String expected) throws Exception {
        System.out.println("Downloading " + url);
        Files.createDirectories(archive.getParent());
        Path partial = archive.resolveSibling(archive.getFileName() + ".part");
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial));
            if (response.statusCode() != 200) {
                throw new IOException("Download failed with HTTP status " + response.statusCode());
            }
        }
        String actual = sha256(partial);
        if (!actual.equals(expected)) {
            Files.delete(partial);
            throw new IOException("SHA-256 mismatch for " + url + ": expected " + expected + ", got " + actual);
        }
        Files.move(partial, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void extract(Path archive, Path output) throws IOException {
        Files.createDirectories(output);
        var names = new TreeSet<String>();
        try (var zip = new ZipInputStream(Files.newInputStream(archive))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                // Only the file name is used, never the directories inside the archive.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (entry.isDirectory() || !name.startsWith("book") || !name.endsWith(".svg")) {
                    continue;
                }
                if (!ICON_NAME.matcher(name).matches() || !names.add(name)) {
                    throw new IOException("Unexpected or duplicate icon name: " + entry.getName());
                }
                Files.copy(zip, output.resolve(name));
            }
        }
        if (names.isEmpty()) {
            throw new IOException("No book*.svg icons found in " + archive);
        }
        String json = names.stream().map(name -> "\"" + name + "\"").collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), json);
        System.out.println("Extracted " + names.size() + " icons to " + output);
    }

    /** Deletes the files of a directory that holds no subdirectories. */
    private static void clear(Path directory) throws IOException {
        if (Files.isDirectory(directory)) {
            try (var files = Files.newDirectoryStream(directory)) {
                for (Path file : files) {
                    Files.delete(file);
                }
            }
        }
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
