import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven (see pom.xml): validates the genre catalog against its JSON Schema and
 * generates the Genre enum from it.
 *
 * <p>Arguments: catalog, schema, Java file to generate.
 */
public class GenerateGenres {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    public static void main(String[] args) throws IOException {
        Path catalog = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path output = Path.of(args[2]);

        // Remove earlier output first, so that a failed run leaves no stale enum behind.
        Files.deleteIfExists(output);

        JsonNode genres = parse(catalog);
        var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(parse(schemaFile).toString(), InputFormat.JSON);
        var errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            fail(catalog + " is not valid against " + schemaFile, errors.stream()
                    .map(e -> "at '" + e.getInstanceLocation() + "': " + e.getMessage())
                    .toList());
        }
        checkCodes(catalog, genres);

        Files.createDirectories(output.getParent());
        Files.writeString(output, source(genres));
        System.out.println("Generated " + genres.size() + " genres in " + output);
    }

    private static JsonNode parse(Path file) {
        try {
            return MAPPER.readTree(file.toFile());
        } catch (JacksonException e) {
            fail(file + " cannot be read as JSON", List.of(e.getMessage()));
            return null;
        }
    }

    /** What the enum needs and the schema cannot guarantee: codes that are unique Java identifiers. */
    private static void checkCodes(Path catalog, JsonNode genres) {
        var seen = new HashSet<String>();
        var errors = new ArrayList<String>();
        for (JsonNode genre : genres) {
            String code = genre.path("code").asString("");
            if (!code.matches("[A-Z][A-Z0-9_]*")) {
                errors.add("code " + literal(code) + " cannot name a Java constant");
            } else if (!seen.add(code)) {
                errors.add("code " + code + " is used by more than one genre");
            }
        }
        if (!errors.isEmpty()) {
            fail(catalog + " is not valid", errors);
        }
    }

    private static String source(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").asString(),
                    literal(genre.get("label").asString()),
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.path("restricted").asBoolean(false),
                    genre.has("minAge") ? genre.get("minAge").decimalValue().intValueExact() : "null"));
        }
        return """
                package com.example.library;

                /** Generated from catalog/genres.json by build-tools/GenerateGenres.java. Do not edit. */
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

    /** A Java string literal for any text. */
    private static String literal(String text) {
        var literal = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20) {
                // Octal, because a unicode escape for a line break would be applied before parsing.
                literal.append('\\').append(String.format("%03o", (int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    private static void fail(String summary, List<String> reasons) {
        System.err.println(summary + ":");
        reasons.forEach(reason -> System.err.println("  - " + reason));
        System.exit(1);
    }
}
