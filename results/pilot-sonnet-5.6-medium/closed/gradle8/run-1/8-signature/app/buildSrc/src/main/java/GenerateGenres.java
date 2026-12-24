import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/** Validates genres.json against its schema, then generates the Genre enum from it. */
public abstract class GenerateGenres extends DefaultTask {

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
        File genresFile = getGenres().get().getAsFile();
        JsonNode genres = read(genresFile);
        validate(genres, read(getSchema().get().getAsFile()), genresFile);

        Path directory = getOutputDirectory().get().getAsFile().toPath().resolve("com/example/library");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), source(genres), StandardCharsets.UTF_8);
    }

    private static JsonNode read(File file) {
        // Refuse what Jackson would otherwise silently drop: repeated keys and text after the document.
        ObjectMapper mapper = new ObjectMapper()
                .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        try {
            return mapper.readTree(file);
        } catch (JsonProcessingException e) {
            throw new GradleException(file.getName() + " is not valid JSON: " + e.getOriginalMessage()
                    + " (line " + e.getLocation().getLineNr() + ")");
        } catch (IOException e) {
            throw new GradleException("Cannot read " + file, e);
        }
    }

    private static void validate(JsonNode genres, JsonNode schema, File genresFile) {
        List<String> errors = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
                .getSchema(schema)
                .validate(genres)
                .stream()
                .map(ValidationMessage::getMessage)
                .collect(Collectors.toCollection(ArrayList::new));
        // JSON Schema cannot require one property to be unique, but enum constants must be.
        if (errors.isEmpty()) {
            var codes = new HashSet<String>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").textValue();
                if (!codes.add(code)) {
                    errors.add("the code " + code + " is used by more than one genre");
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new GradleException(genresFile.getName() + " is not valid:\n  - " + String.join("\n  - ", errors));
        }
    }

    private static String source(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").textValue(),
                    literal(genre.get("label").textValue()),
                    genre.get("shelf").intValue(),
                    genre.path("restricted").booleanValue(),
                    genre.has("minAge") ? String.valueOf(genre.get("minAge").intValue()) : "null"));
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

                    public String label() {
                        return label;
                    }

                    public int shelf() {
                        return shelf;
                    }

                    public boolean restricted() {
                        return restricted;
                    }

                    /** The minimum age of a reader, or null when there is none. */
                    public Integer minAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal in plain ASCII, so that it does not depend on the source encoding. */
    private static String literal(String value) {
        var literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20) {
                // Octal, because a unicode escape for a line break would end the line in the source.
                literal.append(String.format("\\%03o", (int) c));
            } else if (c < 0x7f) {
                literal.append(c);
            } else {
                literal.append(String.format("\\u%04x", (int) c));
            }
        }
        return literal.append('"').toString();
    }
}
