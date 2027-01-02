package com.example.gradle;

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

/** Downloads an icon archive, checks it, and extracts some of its SVG icons along with an index.json. */
@CacheableTask
public abstract class FetchIcons extends DefaultTask {

    private static final String SUFFIX = ".svg";

    @Input
    public abstract Property<String> getUrl();

    /** Expected SHA-256 of the archive, in hexadecimal. */
    @Input
    public abstract Property<String> getSha256();

    /** Only the icons whose file name starts with this prefix are extracted. */
    @Input
    public abstract Property<String> getPrefix();

    /** Root of the generated resources. Its previous content is deleted. */
    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    /** Where to put the icons, relative to the output directory. */
    @Input
    public abstract Property<String> getIconsPath();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void fetch() throws IOException, InterruptedException {
        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path icons = Files.createDirectories(
                getOutputDirectory().get().getAsFile().toPath().resolve(getIconsPath().get()));
        Path archive = getTemporaryDir().toPath().resolve("icons.zip");
        try {
            download(archive);
            verify(archive);
            SortedSet<String> names = extract(archive, icons);
            Files.writeString(icons.resolve("index.json"), JsonOutput.toJson(names));
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    private void download(Path archive) throws IOException, InterruptedException {
        URI uri = URI.create(getUrl().get());
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(2)).build();
            int status = client.send(request, HttpResponse.BodyHandlers.ofFile(archive)).statusCode();
            if (status != 200) {
                throw new GradleException("Cannot download " + uri + ": HTTP status " + status);
            }
        }
    }

    private void verify(Path archive) throws IOException {
        String actual = sha256(archive);
        if (!actual.equalsIgnoreCase(getSha256().get())) {
            throw new GradleException("Wrong SHA-256 for " + getUrl().get()
                    + ": expected " + getSha256().get() + " but was " + actual);
        }
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            DigestInputStream digest = new DigestInputStream(in, MessageDigest.getInstance("SHA-256"));
            digest.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(digest.getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private SortedSet<String> extract(Path archive, Path icons) throws IOException {
        SortedSet<String> names = new TreeSet<>();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (!entry.isDirectory() && name.startsWith(getPrefix().get()) && name.endsWith(SUFFIX)) {
                    Files.copy(zip, icons.resolve(name));
                    names.add(name);
                }
            }
        }
        if (names.isEmpty()) {
            throw new GradleException("No " + getPrefix().get() + "*" + SUFFIX + " icon in " + getUrl().get());
        }
        return names;
    }
}
