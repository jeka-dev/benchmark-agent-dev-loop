import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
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
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Build task run by Maven (see pom.xml): downloads the Bootstrap icons archive, checks its SHA-256, extracts the
 * book*.svg icons and writes index.json.
 *
 * <p>Arguments: URL, expected SHA-256, file in which to keep the download, output directory (emptied first).
 */
public class FetchIcons {

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expectedHash = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Emptied before anything can fail, so that icons of an earlier build never survive a failed one.
        delete(output);
        byte[] zip = fetch(url, expectedHash, archive);
        TreeMap<String, byte[]> icons = bookIcons(zip);
        if (icons.isEmpty()) {
            throw new IOException("No book*.svg icon in " + url);
        }

        Files.createDirectories(output);
        for (var icon : icons.entrySet()) {
            Files.write(output.resolve(icon.getKey()), icon.getValue());
        }
        String index = icons.keySet().stream()
                .map(name -> '"' + name.replace("\\", "\\\\").replace("\"", "\\\"") + '"')
                .collect(Collectors.joining(",", "[", "]"));
        Files.writeString(output.resolve("index.json"), index, StandardCharsets.UTF_8);
        System.out.println("Extracted " + icons.size() + " icons to " + output);
    }

    /** Returns the archive, reusing an earlier download only if it still has the expected hash. */
    private static byte[] fetch(URI url, String expectedHash, Path archive) throws Exception {
        if (Files.isRegularFile(archive)) {
            byte[] kept = Files.readAllBytes(archive);
            if (sha256(kept).equalsIgnoreCase(expectedHash)) {
                return kept;
            }
        }
        System.out.println("Downloading " + url);
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                throw new IOException("Download of " + url + " failed with status " + response.statusCode());
            }
            String actualHash = sha256(response.body());
            if (!actualHash.equalsIgnoreCase(expectedHash)) {
                throw new IOException("SHA-256 mismatch for " + url + ": expected " + expectedHash
                        + " but got " + actualHash);
            }
            Files.createDirectories(archive.toAbsolutePath().getParent());
            Files.write(archive, response.body());
            return response.body();
        }
    }

    /** The icons by file name, sorted. Directories inside the archive are dropped, so nothing can escape. */
    private static TreeMap<String, byte[]> bookIcons(byte[] zip) throws IOException {
        TreeMap<String, byte[]> icons = new TreeMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!entry.isDirectory() && name.startsWith("book") && name.endsWith(".svg")
                        && icons.put(name, in.readAllBytes()) != null) {
                    throw new IOException("Two icons named " + name);
                }
            }
        }
        return icons;
    }

    private static String sha256(byte[] bytes) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static void delete(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            List<Path> deepestFirst = paths.sorted(Comparator.reverseOrder()).toList();
            for (Path path : deepestFirst) {
                Files.delete(path);
            }
        }
    }
}
