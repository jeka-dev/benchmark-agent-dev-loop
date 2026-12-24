import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.regex.JoniRegularExpressionFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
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

/** Validates the genre catalog against its JSON Schema, then writes the Genre enum from it. */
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
        Path genresFile = getGenres().get().getAsFile().toPath();
        JsonNode genres = read(genresFile);
        validate(genres, read(getSchema().get().getAsFile().toPath()), genresFile);

        Path directory = getOutputDirectory().get().getAsFile().toPath().resolve("com/example/library");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), source(genres), StandardCharsets.UTF_8);
    }

    private static JsonNode read(Path file) throws IOException {
        // Refuse what a lenient parser would silently drop: repeated keys and text after the value.
        JsonMapper mapper = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
        try {
            JsonNode json = mapper.readTree(Files.readAllBytes(file));
            if (json.isMissingNode()) {
                throw new GradleException(file + " is empty");
            }
            return json;
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private static void validate(JsonNode genres, JsonNode schema, Path genresFile) {
        SchemaRegistryConfig config = SchemaRegistryConfig.builder()
                .regularExpressionFactory(JoniRegularExpressionFactory.getInstance())
                .build();
        List<Error> errors = SchemaRegistry
                .withDefaultDialect(SpecificationVersion.DRAFT_2020_12, builder -> builder.schemaRegistryConfig(config))
                .getSchema(schema)
                .validate(genres);
        if (!errors.isEmpty()) {
            throw invalid(genresFile, errors.stream()
                    .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .toList());
        }

        // A JSON Schema cannot require one property to be unique across the items of an array.
        var codes = new HashSet<String>();
        List<String> duplicates = new ArrayList<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                duplicates.add("the code " + code + " is used more than once");
            }
        }
        if (!duplicates.isEmpty()) {
            throw invalid(genresFile, duplicates);
        }
    }

    private static GradleException invalid(Path file, List<String> reasons) {
        return new GradleException(file + " is not valid:\n - " + String.join("\n - ", reasons));
    }

    private static String source(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").asString(),
                    literal(genre.get("label").asString()),
                    // The schema's "integer" also admits forms such as 12.0.
                    genre.get("shelf").decimalValue().intValueExact(),
                    restricted != null && restricted.asBoolean(),
                    minAge == null ? "null" : minAge.decimalValue().intValueExact()));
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
                """.formatted(constants.stream().collect(Collectors.joining(",\n")));
    }

    /** Writes a string as a Java string literal. */
    private static String literal(String value) {
        var literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20) {
                // Octal, because javac turns \\u escapes into characters before reading the literal.
                literal.append("\\%03o".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }
}
