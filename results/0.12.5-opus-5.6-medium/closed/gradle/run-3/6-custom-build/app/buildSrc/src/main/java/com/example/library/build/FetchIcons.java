package com.example.library.build;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Collections;
import java.util.HexFormat;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;

/** Downloads an icon archive, checks its SHA-256, and extracts the selected icons along with an index of them. */
public abstract class FetchIcons extends DefaultTask {

    @Input
    public abstract Property<String> getUrl();

    @Input
    public abstract Property<String> getSha256();

    /** Only the icons whose file name starts with this are kept. */
    @Input
    public abstract Property<String> getNamePrefix();

    /** Path of the icons inside the output directory. */
    @Input
    public abstract Property<String> getIconsPath();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void fetch() throws IOException, InterruptedException {
        Path archive = getTemporaryDir().toPath().resolve("icons.zip");
        download(archive);
        verify(archive);

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path icons = getOutputDirectory().get().getAsFile().toPath().resolve(getIconsPath().get());
        Files.createDirectories(icons);
        writeIndex(extract(archive, icons), icons.resolve("index.json"));
    }

    private void download(Path archive) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(getUrl().get()))
                    .timeout(Duration.ofMinutes(2))
                    .build();
            HttpResponse<Path> response = client.send(request, BodyHandlers.ofFile(archive));
            if (response.statusCode() != 200) {
                throw new GradleException("Downloading " + getUrl().get() + " failed: HTTP " + response.statusCode());
            }
        }
    }

    private void verify(Path archive) throws IOException {
        String expected = getSha256().get();
        String actual = sha256(archive);
        if (!actual.equalsIgnoreCase(expected)) {
            throw new GradleException(
                    "SHA-256 mismatch for " + getUrl().get() + ": expected " + expected + " but was " + actual);
        }
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file);
                DigestInputStream digest = new DigestInputStream(in, MessageDigest.getInstance("SHA-256"))) {
            digest.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(digest.getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private SortedSet<String> extract(Path archive, Path target) throws IOException {
        SortedSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                // The bare file name, so that no entry can be written outside the target directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith(getNamePrefix().get()) && name.endsWith(".svg")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        Files.copy(in, target.resolve(name));
                    }
                    names.add(name);
                }
            }
        }
        if (names.isEmpty()) {
            throw new GradleException("No matching icon in " + getUrl().get());
        }
        return names;
    }

    private static void writeIndex(SortedSet<String> names, Path index) throws IOException {
        String json = names.stream()
                .map(name -> "\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .collect(Collectors.joining(",\n  ", "[\n  ", "\n]\n"));
        Files.writeString(index, json, StandardCharsets.UTF_8);
    }
}
