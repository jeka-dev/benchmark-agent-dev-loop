import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import javax.lang.model.SourceVersion;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven: validates the genre catalog against its JSON Schema and generates the
 * {@code Genre} enum from it. Any failure exits non-zero, which fails the build.
 *
 * <p>Arguments: catalog file, schema file, source root to generate into.
 */
public class GenerateGenres {

    public static void main(String[] args) throws IOException {
        Path catalog = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path target = Path.of(args[2]).resolve("com/example/library/Genre.java");

        // Never leave the result of an earlier build behind.
        Files.deleteIfExists(target);

        JsonNode genres = parse(catalog);
        Schema compiled = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(parse(schema));
        List<Error> errors = compiled.validate(genres);
        if (!errors.isEmpty()) {
            fail(catalog + " does not match " + schema, errors.stream()
                    .map(e -> "at '" + e.getInstanceLocation() + "': " + e.getMessage())
                    .toList());
        }

        Files.createDirectories(target.getParent());
        Files.writeString(target, source(catalog, genres));
        System.out.println("Generated " + genres.size() + " genres in " + target);
    }

    private static JsonNode parse(Path file) {
        // Reject what a lenient parser would silently drop: repeated keys and text after the value.
        var mapper = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
        try {
            return mapper.readTree(file);
        } catch (JacksonException e) {
            fail(file + " is not valid JSON", List.of(e.getMessage()));
            throw e;
        }
    }

    private static String source(Path catalog, JsonNode genres) {
        var constants = new ArrayList<String>();
        var codes = new HashSet<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            // The schema cannot require codes to be unique, but enum constants must be.
            if (!codes.add(code)) {
                fail(catalog + " is not usable", List.of("the code " + code + " is used by more than one genre"));
            }
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                fail(catalog + " is not usable", List.of("the code '" + code + "' is not a Java identifier"));
            }
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").asString()),
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.has("restricted") && genre.get("restricted").asBoolean(),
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

                    /** Null when the genre has no minimum age. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal holding exactly this text. */
    private static String literal(String text) {
        var out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (Character.isISOControl(c)) {
                // Octal, because a unicode escape for a line break would break the literal.
                out.append('\\').append(String.format("%03o", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.append('"').toString();
    }

    private static void fail(String summary, List<String> reasons) {
        System.err.println(summary + ":");
        reasons.forEach(reason -> System.err.println("  - " + reason));
        System.exit(1);
    }
}
