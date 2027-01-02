package com.example.library.build;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.lang.model.SourceVersion;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, then generates the {@code Genre} enum from them. */
@CacheableTask
public abstract class GenerateGenres extends DefaultTask {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getGenresFile();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchemaFile();

    @Input
    public abstract Property<String> getPackageName();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void generate() throws IOException {
        File genresFile = getGenresFile().get().getAsFile();
        JsonNode genres = read(genresFile);
        validate(genresFile, genres);

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path source = getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/'))
                .resolve("Genre.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, enumSource(genres), StandardCharsets.UTF_8);
    }

    private static JsonNode read(File file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            throw new GradleException("%s is not valid JSON: line %d, column %d: %s".formatted(
                    file, e.getLocation().getLineNr(), e.getLocation().getColumnNr(), e.getOriginalMessage()), e);
        }
    }

    private void validate(File genresFile, JsonNode genres) throws IOException {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchemaFile().get().getAsFile()));
        List<Error> errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            throw new GradleException(genresFile + " does not match its schema:\n" + errors.stream()
                    .map(error -> "  - " + error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }

        // What the schema cannot express, but a Java enum requires.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!SourceVersion.isName(code)) {
                throw new GradleException(genresFile + ": code '" + code + "' is not a valid Java name");
            }
            if (!codes.add(code)) {
                throw new GradleException(genresFile + ": code '" + code + "' is used by several genres");
            }
        }
    }

    private String enumSource(JsonNode genres) {
        StringBuilder constants = new StringBuilder();
        for (JsonNode genre : genres) {
            if (!constants.isEmpty()) {
                constants.append(",\n");
            }
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.append("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").intValue(),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : String.valueOf(minAge.intValue())));
        }
        return """
                package %s;

                /** Generated from genres.json by the build: do not edit. */
                public enum Genre {

                %s;

                    private final String label;
                    private final int shelf;
                    private final boolean restricted;
                    private final Integer minAge;

                    Genre(String label, int shelf, boolean restricted, Integer minAge) {
                        this.label = label;
                        this.shelf = shelf;
                        this.restricted = restricted;
                        this.minAge = minAge;
                    }

                    public String getLabel() {
                        return label;
                    }

                    public int getShelf() {
                        return shelf;
                    }

                    public boolean isRestricted() {
                        return restricted;
                    }

                    /** The minimum age, or null if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(getPackageName().get(), constants);
    }

    /** An ASCII-only Java string literal, so that the source doesn't depend on any encoding. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal: Java turns unicode escapes into real line breaks before reading the literal.
                literal.append("\\%03o".formatted((int) c));
            } else if (c > '~') {
                literal.append("\\u%04x".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }
}
