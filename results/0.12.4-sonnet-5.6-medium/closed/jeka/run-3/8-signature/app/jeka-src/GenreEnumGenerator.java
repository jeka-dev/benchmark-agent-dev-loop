import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.tool.JkDep;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Generates the source of the 'Genre' enum from a JSON file, once validated against its JSON Schema. */
@JkDep("com.networknt:json-schema-validator:3.0.9")
class GenreEnumGenerator {

    // Refuses duplicated keys and content after the document, which would otherwise be silently ignored
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    static void generate(Path genresFile, Path schemaFile, Path sourceDir) {
        JsonNode genres = read(genresFile);
        validate(genres, read(schemaFile), genresFile);
        JkPathFile.of(sourceDir.resolve("com/example/library/Genre.java")).write(source(genres, genresFile));
    }

    private static JsonNode read(Path file) {
        try {
            return JSON.readTree(JkPathFile.of(file).readAsString());
        } catch (RuntimeException e) {
            throw new IllegalStateException("Cannot read " + file + ": " + e.getMessage(), e);
        }
    }

    private static void validate(JsonNode genres, JsonNode schemaNode, Path genresFile) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        List<String> errors = schema.validate(genres).stream()
                .map(error -> "  at '" + error.getInstanceLocation() + "': " + error.getMessage())
                .toList();
        if (!errors.isEmpty()) {
            throw invalid(genresFile, errors);
        }
    }

    private static String source(JsonNode genres, Path genresFile) {
        var constants = new ArrayList<String>();
        var codes = new HashSet<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // A schema can't require the codes to be unique
            if (!codes.add(code)) {
                throw invalid(genresFile, List.of("  several genres have the code " + code));
            }
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").asInt(),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : minAge.asInt()));
        }
        return """
                package com.example.library;

                /** Generated from catalog/genres.json by the build: don't edit. */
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

                    /** Null when the genre has no minimum age. */
                    public Integer minAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** Java string literal of the value. Octal escapes are used, as unicode ones are interpreted too early. */
    private static String literal(String value) {
        var result = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                result.append('\\').append(c);
            } else if (c < ' ') {
                result.append("\\%03o".formatted((int) c));
            } else {
                result.append(c);
            }
        }
        return result.append('"').toString();
    }

    private static IllegalStateException invalid(Path file, List<String> errors) {
        return new IllegalStateException(file + " is not valid:\n" + String.join("\n", errors));
    }
}
