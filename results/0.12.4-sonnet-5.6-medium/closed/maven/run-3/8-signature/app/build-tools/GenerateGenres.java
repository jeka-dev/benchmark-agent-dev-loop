import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.SourceVersion;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task: validates the genre catalog against its JSON Schema and generates the Genre enum.
 * Run by Maven (see pom.xml); it is not part of the application.
 *
 * <p>Arguments: catalog file, schema file, source output directory.
 */
public class GenerateGenres {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static void main(String[] args) throws IOException {
        Path catalog = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path source = Path.of(args[2]).resolve("com/example/library/Genre.java");

        // A failed build must not leave the enum of an earlier one behind.
        Files.deleteIfExists(source);

        JsonNode genres = read(catalog);
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(Files.readString(schema), InputFormat.JSON)
                .validate(genres);
        if (!errors.isEmpty()) {
            StringBuilder reasons = new StringBuilder(catalog + " does not match " + schema + ":");
            for (Error error : errors) {
                reasons.append("\n  at '").append(error.getInstanceLocation()).append("': ")
                        .append(error.getMessage());
            }
            fail(reasons.toString());
        }

        Files.createDirectories(source.getParent());
        Files.writeString(source, generate(catalog, genres), StandardCharsets.UTF_8);
        System.out.println("Generated " + genres.size() + " genres in " + source);
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException e) {
            fail(file + " is not valid JSON: " + e.getMessage());
            return null;
        }
    }

    private static String generate(Path catalog, JsonNode genres) {
        Set<String> codes = new HashSet<>();
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // The schema cannot require unique codes, and an enum cannot do without.
            if (!codes.add(code)) {
                fail(catalog + ": the code " + code + " is used by more than one genre");
            }
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                fail(catalog + ": the code " + code + " cannot name a Java constant");
            }
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").stringValue()),
                    // "12.0" is an integer to JSON Schema, hence the conversion.
                    genre.get("shelf").decimalValue().intValueExact(),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : minAge.decimalValue().intValueExact()));
        }
        return """
                package com.example.library;

                /** Generated from catalog/genres.json by the build. Do not edit. */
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
                """.formatted(String.join(",\n", constants));
    }

    /** The text as a Java string literal, in ASCII. */
    private static String literal(String text) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20) {
                // Octal: a Unicode escape for a line break would break the source line.
                literal.append("\\%03o".formatted((int) c));
            } else if (c < 0x7f) {
                literal.append(c);
            } else {
                literal.append("\\u%04x".formatted((int) c));
            }
        }
        return literal.append('"').toString();
    }

    private static void fail(String reason) {
        System.err.println(reason);
        System.exit(1);
    }
}
