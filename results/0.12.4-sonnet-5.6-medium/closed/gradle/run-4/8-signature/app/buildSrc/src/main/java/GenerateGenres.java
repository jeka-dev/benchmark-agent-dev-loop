import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.lang.model.SourceVersion;

import com.networknt.schema.Error;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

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

/** Validates the genre catalog against its JSON Schema and generates the Genre enum from it. */
public abstract class GenerateGenres extends DefaultTask {

    /** The properties the enum knows how to hold. */
    private static final Set<String> PROPERTIES = Set.of("code", "label", "shelf", "restricted", "minAge");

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
        File catalogFile = getCatalog().get().getAsFile();
        JsonNode genres = read(catalogFile);
        validate(genres, read(getSchema().get().getAsFile()), catalogFile);

        List<String> constants = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            for (String property : genre.propertyNames()) {
                if (!PROPERTIES.contains(property)) {
                    throw new GradleException("The Genre generator does not handle the property '" + property
                            + "'. Add it to GenerateGenres.");
                }
            }
            String code = genre.get("code").asString();
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                throw new GradleException(catalogFile + ": code '" + code + "' is not a valid Java name");
            }
            // The schema's uniqueItems only rejects entries that are identical as a whole.
            if (!codes.add(code)) {
                throw new GradleException(catalogFile + ": code '" + code + "' is used more than once");
            }
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").asString()),
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.has("restricted") && genre.get("restricted").asBoolean(),
                    genre.has("minAge") ? genre.get("minAge").decimalValue().intValueExact() : "null"));
        }

        Path directory = getOutputDirectory().get().getAsFile().toPath().resolve("com/example/library/genre");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), TEMPLATE.formatted(String.join(",\n", constants)),
                StandardCharsets.UTF_8);
    }

    private static JsonNode read(File file) {
        JsonMapper mapper = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
        try {
            return mapper.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private static void validate(JsonNode genres, JsonNode schema, File catalogFile) {
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        // A mistake in the schema itself could otherwise let anything through.
        check(registry.getSchema(SchemaLocation.of(SpecificationVersion.DRAFT_2020_12.getDialectId()))
                .validate(schema), "The genre schema is not a valid JSON Schema");
        check(registry.getSchema(schema).validate(genres), catalogFile + " does not match its schema");
    }

    private static void check(List<Error> errors, String message) {
        if (!errors.isEmpty()) {
            throw new GradleException(message + ":\n" + errors.stream()
                    .map(error -> "  at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }
    }

    /** A Java string literal. Control characters are written as octal escapes. */
    private static String literal(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20) {
                out.append('\\').append(String.format("%03o", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.append('"').toString();
    }

    private static final String TEMPLATE = """
            package com.example.library.genre;

            // Generated from catalog/genres.json by the generateGenres task. Do not edit.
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

                /** Null when the genre has no minimum age. */
                public Integer getMinAge() {
                    return minAge;
                }
            }
            """;
}
