import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build step: validates genres.json against its JSON Schema and generates the Genre enum from it.
 * Any failure explains itself and exits non-zero, which fails the build.
 *
 * <p>Usage: java GenerateGenres.java &lt;genres.json&gt; &lt;schema&gt; &lt;source root&gt;
 */
public class GenerateGenres {

    private static final JsonMapper JSON =
            JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

    public static void main(String[] args) throws IOException {
        Path data = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path target = Path.of(args[2], "com", "example", "library", "Genre.java");

        // A failed build must not leave the enum of an earlier one behind.
        Files.deleteIfExists(target);

        JsonNode genres = parse(data);
        validate(genres, data, schema);
        String source = generate(genres, data);

        Files.createDirectories(target.getParent());
        Files.writeString(target, source);
        System.out.println("Generated Genre with " + genres.size() + " constants");
    }

    private static JsonNode parse(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException e) {
            throw fail(file + " is not valid JSON: " + e.getMessage());
        }
    }

    private static void validate(JsonNode genres, Path data, Path schema) throws IOException {
        var errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(Files.readString(schema), InputFormat.JSON)
                .validate(genres);
        if (!errors.isEmpty()) {
            StringBuilder message = new StringBuilder(data + " does not match " + schema + ":");
            errors.forEach(error -> message.append("\n  at '")
                    .append(error.getInstanceLocation())
                    .append("': ")
                    .append(error.getMessage()));
            throw fail(message.toString());
        }
    }

    private static String generate(JsonNode genres, Path data) {
        Set<String> codes = new HashSet<>();
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // The schema cannot require codes to be unique.
            if (!codes.add(code)) {
                throw fail(data + ": code " + code + " is used by more than one genre");
            }
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").intValue(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    minAge == null ? "null" : Integer.toString(minAge.intValue())));
        }
        return """
                package com.example.library;

                /** Generated from catalog/genres.json by build/GenerateGenres.java. Do not edit. */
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

                    /** Null when the genre has no age limit. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal. Unicode escapes are avoided: the compiler expands them before reading strings. */
    private static String literal(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (Character.isISOControl(c)) {
                out.append('\\').append(String.format("%03o", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.append('"').toString();
    }

    /** Reports the problem without a stack trace. */
    private static AssertionError fail(String message) {
        System.err.println(message);
        System.exit(1);
        return new AssertionError();
    }
}
