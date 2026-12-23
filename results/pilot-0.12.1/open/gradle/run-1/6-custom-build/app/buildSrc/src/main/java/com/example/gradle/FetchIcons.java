package com.example.gradle;

import groovy.json.JsonOutput;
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
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/** Downloads an icon archive, checks it, and extracts some of its SVG files along with an index of their names. */
@DisableCachingByDefault(because = "Up-to-date checks are enough to avoid repeated downloads")
public abstract class FetchIcons extends DefaultTask {

    private static final String EXTENSION = ".svg";

    /** Address of the zip archive. */
    @Input
    public abstract Property<String> getUrl();

    /** Expected SHA-256 of the archive, in hexadecimal. */
    @Input
    public abstract Property<String> getSha256();

    /** Only the icons whose file name starts with this prefix are extracted. */
    @Input
    public abstract Property<String> getPrefix();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void fetch() throws IOException, InterruptedException {
        byte[] archive = download();
        verify(archive);

        Path output = getOutputDirectory().get().getAsFile().toPath();
        getFileSystem().delete(spec -> spec.delete(output));
        Files.createDirectories(output);

        TreeSet<String> names = extract(archive, output);
        if (names.isEmpty()) {
            throw new GradleException("No icon starts with '" + getPrefix().get() + "' in " + getUrl().get());
        }
        Files.writeString(output.resolve("index.json"), JsonOutput.toJson(names), StandardCharsets.UTF_8);
        getLogger().info("Extracted {} icons to {}", names.size(), output);
    }

    private byte[] download() throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(getUrl().get()))
                .timeout(Duration.ofMinutes(2))
                .build();
        HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new GradleException("Downloading " + getUrl().get() + " failed: HTTP " + response.statusCode());
        }
        return response.body();
    }

    private void verify(byte[] archive) {
        String actual;
        try {
            actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(archive));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
        if (!actual.equalsIgnoreCase(getSha256().get())) {
            throw new GradleException("SHA-256 mismatch for %s: expected %s but was %s"
                    .formatted(getUrl().get(), getSha256().get(), actual));
        }
    }

    private TreeSet<String> extract(byte[] archive, Path output) throws IOException {
        TreeSet<String> names = new TreeSet<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                // Only the last segment is used, so an entry cannot be written outside the output directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith(getPrefix().get()) && name.endsWith(EXTENSION)) {
                    Files.copy(zip, output.resolve(name)); // fails if two entries have the same name
                    names.add(name);
                }
            }
        }
        return names;
    }
}
