import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import com.networknt.schema.Error;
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

/** Validates the genres against their JSON Schema and generates the {@code Genre} enum from them. */
public abstract class GenerateGenreEnum extends DefaultTask {

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getGenres();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchema();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @TaskAction
    public void generate() throws IOException {
        JsonMapper json = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
        JsonNode genres = read(json, getGenres().get().getAsFile().toPath());
        JsonNode schema = read(json, getSchema().get().getAsFile().toPath());

        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres);
        if (!errors.isEmpty()) {
            throw invalid(errors.stream()
                    .map(e -> "at '" + e.getInstanceLocation() + "': " + e.getMessage())
                    .collect(Collectors.joining("\n  ")));
        }

        Path target = getOutputDirectory().get().getAsFile().toPath().resolve("com/example/library/Genre.java");
        Files.createDirectories(target.getParent());
        Files.writeString(target, source(genres), StandardCharsets.UTF_8);
    }

    private JsonNode read(JsonMapper json, Path file) throws IOException {
        try {
            return json.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            throw new GradleException(file.getFileName() + " is not readable JSON: " + e.getMessage(), e);
        }
    }

    private String source(JsonNode genres) {
        var codes = new HashSet<String>();
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            // The schema allows two genres with the same code, and its pattern is not a guarantee for Java
            if (!code.matches("[A-Z][A-Z0-9_]*")) {
                throw invalid("code " + literal(code) + " cannot be the name of a Java constant");
            }
            if (!codes.add(code)) {
                throw invalid("code " + code + " is used by more than one genre");
            }
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").asString()),
                    genre.get("shelf").intValue(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    genre.has("minAge") ? "Integer.valueOf(" + genre.get("minAge").intValue() + ")" : "null"));
        }
        return """
                package com.example.library;

                // Generated from catalog/genres.json by the build. Do not edit.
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

                    public String label() {
                        return label;
                    }

                    public int shelf() {
                        return shelf;
                    }

                    public boolean restricted() {
                        return restricted;
                    }

                    /** The minimum age of a reader, or null if there is none. */
                    public Integer minAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal, in plain ASCII. */
    private static String literal(String value) {
        var literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20 || c == 0x7f) {
                // Octal, because a unicode escape of a line break would be applied before the literal is read
                literal.append("\\%03o".formatted((int) c));
            } else if (c > 0x7f) {
                literal.append("\\u%04x".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    private GradleException invalid(String reason) {
        return new GradleException(getGenres().get().getAsFile().getName() + " is not valid:\n  " + reason);
    }
}
