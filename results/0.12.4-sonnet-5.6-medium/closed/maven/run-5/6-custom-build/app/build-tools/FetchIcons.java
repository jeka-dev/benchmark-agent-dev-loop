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
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Build step, run by Maven: downloads the icon archive, checks its SHA-256, extracts the book*.svg icons
 * and writes index.json.
 *
 * <p>Arguments: archive URL, expected SHA-256, where to keep the archive, output directory.
 */
public class FetchIcons {

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String sha256 = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Removed first, so that a failed build leaves no icons from an earlier one.
        deleteFiles(output);
        fetch(url, sha256, archive);
        extract(archive, output);
    }

    /** Downloads the archive, unless a copy with the right checksum is already there. */
    private static void fetch(URI url, String sha256, Path archive) throws Exception {
        if (Files.exists(archive) && sha256(archive).equalsIgnoreCase(sha256)) {
            return;
        }
        Files.createDirectories(archive.getParent());
        Path download = archive.resolveSibling(archive.getFileName() + ".part");
        System.out.println("Downloading " + url);
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(5)).build();
            int status = client.send(request, HttpResponse.BodyHandlers.ofFile(download)).statusCode();
            if (status != 200) {
                throw new IOException("Download failed with HTTP status " + status + ": " + url);
            }
        }
        String actual = sha256(download);
        if (!actual.equalsIgnoreCase(sha256)) {
            Files.delete(download);
            throw new IOException("SHA-256 mismatch for " + url + ": expected " + sha256 + " but was " + actual);
        }
        Files.move(download, archive, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void extract(Path archive, Path output) throws IOException {
        var icons = new TreeMap<String, ZipEntry>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                // Only the file name is used, so an entry cannot be written outside the output directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.matches("book[A-Za-z0-9._-]*\\.svg") && icons.put(name, entry) != null) {
                    throw new IOException("Two icons named " + name);
                }
            }
            if (icons.isEmpty()) {
                throw new IOException("No book*.svg icon in " + archive);
            }
            Files.createDirectories(output);
            for (var icon : icons.entrySet()) {
                try (InputStream in = zip.getInputStream(icon.getValue())) {
                    Files.copy(in, output.resolve(icon.getKey()));
                }
            }
        }
        String index = icons.keySet().stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), index);
        System.out.println("Extracted " + icons.size() + " icons to " + output);
    }

    private static void deleteFiles(Path directory) throws IOException {
        if (Files.isDirectory(directory)) {
            try (var files = Files.newDirectoryStream(directory)) {
                for (Path file : files) {
                    Files.delete(file);
                }
            }
        }
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }
}
