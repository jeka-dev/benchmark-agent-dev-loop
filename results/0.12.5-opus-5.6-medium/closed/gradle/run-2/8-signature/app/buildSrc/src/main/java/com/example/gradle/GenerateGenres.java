package com.example.gradle;

import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, and generates the Genre enum from them. */
@CacheableTask
public abstract class GenerateGenres extends DefaultTask {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getGenres();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchema();

    /** Package of the generated enum. */
    @Input
    public abstract Property<String> getPackageName();

    /** Root of the generated sources. Its previous content is deleted. */
    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void generate() throws IOException {
        File file = getGenres().get().getAsFile();
        JsonNode genres = read(file);
        List<String> problems = validate(genres, read(getSchema().get().getAsFile()));
        if (!problems.isEmpty()) {
            throw new GradleException(file + " is not valid:\n  - " + String.join("\n  - ", problems));
        }

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path directory = Files.createDirectories(getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/')));
        Files.writeString(directory.resolve("Genre.java"), source(genres));
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not well-formed JSON: " + e.getMessage(), e);
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schema) {
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres);
        if (!errors.isEmpty()) {
            return errors.stream().map(Error::toString).toList();
        }
        // The schema cannot express that codes are unique, but the constants of an enum have to be.
        List<String> duplicates = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                duplicates.add("the code " + code + " is used by several genres");
            }
        }
        return duplicates;
    }

    private String source(JsonNode genres) {
        String constants = genres.valueStream()
                .map(GenerateGenres::constant)
                .collect(Collectors.joining(",\n"));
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

                    public String getCode() {
                        return name();
                    }

                    public String getLabel() {
                        return label;
                    }

                    public int getShelf() {
                        return shelf;
                    }

                    /** False when not specified. */
                    public boolean isRestricted() {
                        return restricted;
                    }

                    /** Null when there is no minimum age. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(getPackageName().get(), constants);
    }

    private static String constant(JsonNode genre) {
        JsonNode minAge = genre.get("minAge");
        return "    %s(%s, %d, %b, %s)".formatted(
                genre.get("code").asString(),
                literal(genre.get("label").asString()),
                genre.get("shelf").asInt(),
                genre.path("restricted").asBoolean(false),
                minAge == null ? "null" : Integer.toString(minAge.asInt()));
    }

    /** Java string literal, in ASCII so that it does not depend on the encoding used by the compiler. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal, as a Unicode escape would be a raw line break for the compiler.
                literal.append("\\%03o".formatted((int) c));
            } else if (c < 127) {
                literal.append(c);
            } else {
                literal.append("\\u%04x".formatted((int) c));
            }
        }
        return literal.append('"').toString();
    }
}
