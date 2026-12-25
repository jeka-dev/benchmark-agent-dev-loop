import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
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

/** Validates the genre catalog against its JSON Schema and generates the {@code Genre} enum from it. */
public abstract class GenerateGenres extends DefaultTask {

    /** Properties the enum knows how to hold. */
    private static final Set<String> PROPERTIES = Set.of("code", "label", "shelf", "restricted", "minAge");

    // Strict, so that a repeated key or text after the array is reported rather than ignored.
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getCatalog();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchema();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @TaskAction
    public void generate() throws IOException {
        File catalog = getCatalog().get().getAsFile();
        JsonNode genres = read(catalog);
        validate(genres, catalog);

        Path directory = getOutputDirectory().dir("com/example/library").get().getAsFile().toPath();
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), source(genres), StandardCharsets.UTF_8);
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private void validate(JsonNode genres, File catalog) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile()));
        List<String> problems = new ArrayList<>(schema.validate(genres).stream()
                .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                .toList());

        // What the schema cannot express, but the enum requires.
        if (problems.isEmpty()) {
            Set<String> codes = new HashSet<>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    problems.add("code " + code + " is used by more than one genre");
                }
                genre.propertyNames().stream()
                        .filter(name -> !PROPERTIES.contains(name))
                        .forEach(name -> problems.add("the build cannot put property '" + name + "' in the enum"));
            }
        }

        if (!problems.isEmpty()) {
            throw new GradleException(catalog + " is not valid:\n - " + String.join("\n - ", problems));
        }
    }

    private static String source(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    // The schema accepts 12.0 as an integer, hence the conversion.
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    genre.has("minAge") ? genre.get("minAge").decimalValue().intValueExact() : "null"));
        }
        return """
                // Generated from catalog/genres.json by the generateGenres task. Do not edit.
                package com.example.library;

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

                    public boolean isRestricted() {
                        return restricted;
                    }

                    /** The minimum age of a reader, or null if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal, in ASCII. */
    private static String literal(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                result.append('\\').append(c);
            } else if (c < 0x20 || c == 0x7f) {
                // Octal: a unicode escape for a line break would be expanded before the literal is read.
                result.append("\\%03o".formatted((int) c));
            } else if (c < 0x80) {
                result.append(c);
            } else {
                result.append("\\u%04x".formatted((int) c));
            }
        }
        return result.append('"').toString();
    }
}
