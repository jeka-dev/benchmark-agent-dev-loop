package com.example.build;

import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, then generates the Genre enum from them. */
@CacheableTask
public abstract class GenerateGenres extends DefaultTask {

    private static final JsonMapper JSON =
            JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getGenres();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchema();

    @Input
    public abstract Property<String> getPackageName();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    public void generate() throws IOException {
        File file = getGenres().get().getAsFile();
        JsonNode genres = read(file);
        validate(file, genres);

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path directory = getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/'));
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), GenreSource.of(getPackageName().get(), genres));
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private void validate(File file, JsonNode genres) {
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile()))
                .validate(genres);
        if (!errors.isEmpty()) {
            throw new GradleException(file + " does not match its schema:\n" + errors.stream()
                    .map(error -> "  - " + error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }
        // JSON Schema cannot require a property to be unique among the items.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                throw new GradleException(file + " has several genres with the code " + code);
            }
        }
    }
}
