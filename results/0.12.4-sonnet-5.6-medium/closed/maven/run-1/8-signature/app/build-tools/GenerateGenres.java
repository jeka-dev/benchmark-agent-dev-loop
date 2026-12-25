import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build step, run by Maven (see pom.xml): validates genres.json against its JSON Schema
 * and generates the Genre enum from it.
 *
 * <p>Arguments: genres file, schema file, root directory of the generated sources.
 */
public class GenerateGenres {

    public static void main(String[] args) throws IOException {
        Path data = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path source = Path.of(args[2], "com", "example", "library", "Genre.java");

        // Remove the earlier source first, so that a failed run leaves nothing stale behind.
        Files.deleteIfExists(source);

        JsonNode genres = read(data);
        List<String> problems = validate(genres, read(schema));
        if (problems.isEmpty()) {
            problems = duplicateCodes(genres);
        }
        if (!problems.isEmpty()) {
            System.err.println(data + " is not valid:");
            problems.forEach(problem -> System.err.println("  - " + problem));
            System.exit(1);
        }

        Files.createDirectories(source.getParent());
        Files.writeString(source, enumSource(genres), StandardCharsets.UTF_8);
        System.out.println("Generated " + genres.size() + " genres in " + source);
    }

    /** Reads a JSON file, refusing repeated keys and text after the document. */
    private static JsonNode read(Path file) throws IOException {
        JsonMapper mapper = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
        try {
            return mapper.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            System.err.println(file + " is not valid JSON: " + e.getMessage());
            System.exit(1);
            throw e;
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schema) {
        return SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema.toString(), InputFormat.JSON)
                .validate(genres)
                .stream()
                .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                .toList();
    }

    /** The schema cannot express that codes are unique, and an enum needs them to be. */
    private static List<String> duplicateCodes(JsonNode genres) {
        var seen = new HashSet<String>();
        var problems = new ArrayList<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!seen.add(code)) {
                problems.add("code '" + code + "' is used by more than one genre");
            }
        }
        return problems;
    }

    private static String enumSource(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // The schema's pattern may let a final line break through.
            if (!code.matches("[A-Z][A-Z0-9_]*")) {
                System.err.println("Not usable as a Java constant name: " + literal(code));
                System.exit(1);
            }
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").stringValue()),
                    integer(genre.get("shelf")),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    genre.has("minAge") ? integer(genre.get("minAge")) : "null"));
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

    /** JSON Schema counts 12.0 as an integer, so the value is converted rather than copied. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** A Java string literal holding exactly the given text. */
    private static String literal(String text) {
        var out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20 || c == 0x7f) {
                // Octal, because a unicode escape for a line break would break the source.
                out.append("\\%03o".formatted((int) c));
            } else if (c < 0x7f) {
                out.append(c);
            } else {
                out.append("\\u%04x".formatted((int) c));
            }
        }
        return out.append('"').toString();
    }
}
