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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Build task: downloads the icon archive, verifies it, extracts the book*.svg icons and writes
 * index.json. Run by Maven (see pom.xml); it is not part of the application.
 *
 * <p>Arguments: URL, expected SHA-256, archive file, output directory.
 */
public class FetchIcons {

    public static void main(String[] args) throws Exception {
        URI url = URI.create(args[0]);
        String expectedSha256 = args[1];
        Path archive = Path.of(args[2]);
        Path output = Path.of(args[3]);

        // Nothing from an earlier build may survive into the jar.
        delete(output);
        Files.createDirectories(output);
        Files.createDirectories(archive.getParent());

        download(url, archive);
        String actualSha256 = sha256(archive);
        if (!actualSha256.equalsIgnoreCase(expectedSha256)) {
            throw new IOException("SHA-256 mismatch for " + url + ": expected " + expectedSha256
                    + " but got " + actualSha256);
        }

        List<String> names = extract(archive, output);
        if (names.isEmpty()) {
            throw new IOException("No book*.svg icon in " + url);
        }
        Files.writeString(output.resolve("index.json"), toJson(names), StandardCharsets.UTF_8);
        System.out.println("Extracted " + names.size() + " icons to " + output);
    }

    private static void download(URI url, Path target) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build();
            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(target));
            if (response.statusCode() != 200) {
                throw new IOException("Download of " + url + " failed with status " + response.statusCode());
            }
        }
    }

    private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file)));
    }

    /** Returns the sorted names of the extracted files. */
    private static List<String> extract(Path archive, Path output) throws IOException {
        List<String> names = new ArrayList<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                // Only the last part of the path is used, so no entry can land outside the output.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!entry.isDirectory() && name.startsWith("book") && name.endsWith(".svg")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        // Fails on a second file of the same name rather than overwriting.
                        Files.copy(content, output.resolve(name));
                    }
                    names.add(name);
                }
            }
        }
        Collections.sort(names);
        return names;
    }

    private static String toJson(List<String> names) {
        return names.stream()
                .map(name -> '"' + name.replace("\\", "\\\\").replace("\"", "\\\"") + '"')
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static void delete(Path directory) throws IOException {
        if (Files.exists(directory)) {
            try (Stream<Path> paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }
}
