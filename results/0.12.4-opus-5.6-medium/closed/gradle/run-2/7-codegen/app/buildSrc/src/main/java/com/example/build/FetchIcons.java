package com.example.build;

import groovy.json.JsonOutput;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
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

/** Downloads a zip of icons, verifies it, and extracts the selected icons along with an index.json. */
@CacheableTask
public abstract class FetchIcons extends DefaultTask {

    @Input
    public abstract Property<String> getUrl();

    /** Expected SHA-256 of the archive, in lowercase hexadecimal. */
    @Input
    public abstract Property<String> getSha256();

    /** Only the .svg files whose name starts with this prefix are extracted. */
    @Input
    public abstract Property<String> getPrefix();

    /** Path of the icons inside the output directory. */
    @Input
    public abstract Property<String> getTargetPath();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void fetch() throws IOException, InterruptedException {
        Path output = getOutputDirectory().get().getAsFile().toPath();
        getFileSystem().delete(spec -> spec.delete(output));
        Path icons = Files.createDirectories(output.resolve(getTargetPath().get()));

        Path archive = getTemporaryDir().toPath().resolve("icons.zip");
        try {
            download(archive);
            verify(archive);
            extract(archive, icons);
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    private void download(Path archive) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(getUrl().get()))
                .timeout(Duration.ofMinutes(2))
                .build();
        int status = client.send(request, HttpResponse.BodyHandlers.ofFile(archive)).statusCode();
        if (status != 200) {
            throw new GradleException("Downloading " + getUrl().get() + " failed with HTTP status " + status);
        }
    }

    private void verify(Path archive) throws IOException {
        String actual;
        try {
            actual = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(archive)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        if (!actual.equals(getSha256().get())) {
            throw new GradleException("Wrong SHA-256 for " + getUrl().get()
                    + ": expected " + getSha256().get() + " but was " + actual);
        }
    }

    private void extract(Path archive, Path icons) throws IOException {
        TreeSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                // Keeping only the file name also prevents writing outside the output directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith(getPrefix().get()) && name.endsWith(".svg")) {
                    try (InputStream content = zip.getInputStream(entry)) {
                        Files.copy(content, icons.resolve(name)); // fails if two entries share a name
                    }
                    names.add(name);
                }
            }
        }
        if (names.isEmpty()) {
            throw new GradleException("No icon starting with '" + getPrefix().get() + "' in " + getUrl().get());
        }
        Files.writeString(icons.resolve("index.json"), JsonOutput.toJson(names));
    }
}
