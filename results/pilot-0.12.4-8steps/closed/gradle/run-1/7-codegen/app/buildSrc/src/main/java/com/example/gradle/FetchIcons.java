package com.example.gradle;

import groovy.json.JsonOutput;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;

/**
 * Downloads a zip of icons, checks its SHA-256, and extracts the SVG files whose name starts with a prefix,
 * along with an {@code index.json} listing them.
 */
@CacheableTask
public abstract class FetchIcons extends DefaultTask {

    @Input
    public abstract Property<String> getUrl();

    @Input
    public abstract Property<String> getSha256();

    @Input
    public abstract Property<String> getNamePrefix();

    /** Root of the generated resources. */
    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    /** Where to put the icons, relative to the output directory. */
    @Input
    public abstract Property<String> getResourcePath();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void fetch() throws IOException, InterruptedException {
        byte[] zip = download();
        verify(zip);

        // Do not keep icons from a previous version.
        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path directory = getOutputDirectory().dir(getResourcePath()).get().getAsFile().toPath();
        Files.createDirectories(directory);

        SortedSet<String> names = extract(zip, directory);
        if (names.isEmpty()) {
            throw new GradleException("No icon starting with '" + getNamePrefix().get() + "' in " + getUrl().get());
        }
        Files.writeString(directory.resolve("index.json"), JsonOutput.toJson(names));
    }

    private byte[] download() throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(getUrl().get()))
                .timeout(Duration.ofMinutes(2))
                .build();
        HttpResponse<byte[]> response = client.send(request, BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new GradleException("Downloading " + getUrl().get() + " failed: HTTP " + response.statusCode());
        }
        return response.body();
    }

    private void verify(byte[] zip) {
        String actual;
        try {
            actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(zip));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        if (!actual.equalsIgnoreCase(getSha256().get())) {
            throw new GradleException("SHA-256 mismatch for %s: expected %s but was %s"
                    .formatted(getUrl().get(), getSha256().get(), actual));
        }
    }

    private SortedSet<String> extract(byte[] zip, Path directory) throws IOException {
        SortedSet<String> names = new TreeSet<>();
        try (ZipInputStream entries = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!entry.isDirectory() && name.startsWith(getNamePrefix().get()) && name.endsWith(".svg")) {
                    // Fails if two directories of the zip hold a file of the same name.
                    Files.copy(entries, directory.resolve(name));
                    names.add(name);
                }
            }
        }
        return names;
    }
}
