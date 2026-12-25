package com.example.build;

import groovy.json.JsonOutput;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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

/** Downloads a zip of icons, checks it, then extracts some of its SVG files along with an index.json. */
@CacheableTask
public abstract class FetchIcons extends DefaultTask {

    @Input
    public abstract Property<String> getUrl();

    @Input
    public abstract Property<String> getSha256();

    /** Only the SVG files whose name starts with this prefix are extracted. */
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
        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path icons = Files.createDirectories(output.resolve(getTargetPath().get()));

        Path archive = getTemporaryDir().toPath().resolve("icons.zip");
        try {
            download(archive);
            verify(archive);
            SortedSet<String> names = extract(archive, icons);
            Files.writeString(icons.resolve("index.json"), JsonOutput.toJson(names));
            getLogger().info("Extracted {} icons", names.size());
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    private void download(Path archive) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(getUrl().get()))
                    .timeout(Duration.ofMinutes(2))
                    .build();
            int status = http.send(request, HttpResponse.BodyHandlers.ofFile(archive)).statusCode();
            if (status != 200) {
                throw new GradleException("Cannot download " + getUrl().get() + ": HTTP status " + status);
            }
        }
    }

    private void verify(Path archive) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (InputStream in = new DigestInputStream(Files.newInputStream(archive), digest)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        String actual = HexFormat.of().formatHex(digest.digest());
        if (!actual.equalsIgnoreCase(getSha256().get())) {
            throw new GradleException("Wrong SHA-256 for %s: expected %s but was %s"
                    .formatted(getUrl().get(), getSha256().get(), actual));
        }
    }

    private SortedSet<String> extract(Path archive, Path target) throws IOException {
        SortedSet<String> names = new TreeSet<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                // Keeping only the file name also prevents writing outside the target directory.
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith(getPrefix().get()) && name.endsWith(".svg")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        // Fails if two directories of the archive hold the same file name.
                        Files.copy(in, target.resolve(name));
                    }
                    names.add(name);
                }
            }
        }
        if (names.isEmpty()) {
            throw new GradleException("No icon starting with '" + getPrefix().get() + "' in " + getUrl().get());
        }
        return names;
    }
}
