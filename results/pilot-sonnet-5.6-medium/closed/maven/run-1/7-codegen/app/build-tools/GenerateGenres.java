import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build step, run by Maven (see pom.xml): validates the genre catalog against its JSON Schema and
 * generates the Genre enum from it. Any failure exits non-zero, which fails the build.
 *
 * <p>Arguments: catalog file, schema file, source root for the generated enum.
 */
public class GenerateGenres {

    /** Strict, so that a duplicate key or text after the document is not silently ignored. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static void main(String[] args) throws IOException {
        Path catalog = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path target = Path.of(args[2]).resolve("com/example/library/Genre.java");
        try {
            JsonNode genres = read(catalog);
            validate(catalog, genres, read(schema));
            write(target, source(genres));
            System.out.println("Generated " + genres.size() + " genres into " + target);
        } catch (InvalidCatalog e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static final class InvalidCatalog extends RuntimeException {
        InvalidCatalog(String message) {
            super(message);
        }
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            throw new InvalidCatalog(file + " is not valid JSON: " + e.getMessage());
        }
    }

    private static void validate(Path catalog, JsonNode genres, JsonNode schema) {
        var errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres);
        if (!errors.isEmpty()) {
            throw new InvalidCatalog(catalog + " does not match its schema:\n" + errors.stream()
                    .map(error -> "  at " + error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }
        // A schema cannot require one property to be unique across the items of an array.
        var codes = new HashSet<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!codes.add(code)) {
                throw new InvalidCatalog(catalog + " has more than one genre with the code " + code);
            }
        }
    }

    private static String source(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    // The schema accepts 12.0 as an integer.
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    minAge == null ? "null" : minAge.decimalValue().intValueExact()));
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

                    /** Null when there is no minimum age. */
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
            } else if (Character.isISOControl(c)) {
                // Octal, because javac translates unicode escapes before it reads string literals.
                literal.append('\\').append(String.format("%03o", (int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    private static void write(Path target, String source) throws IOException {
        // Leaving an unchanged file alone avoids needless recompilation.
        if (Files.exists(target) && Files.readString(target, StandardCharsets.UTF_8).equals(source)) {
            return;
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, source, StandardCharsets.UTF_8);
    }
}
