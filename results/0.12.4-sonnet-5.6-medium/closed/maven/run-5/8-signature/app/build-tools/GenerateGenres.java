import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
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
 * Build step, run by Maven: validates genres.json against its JSON Schema and generates the Genre enum from it.
 *
 * <p>Arguments: genres file, schema file, root of the generated sources.
 */
public class GenerateGenres {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static void main(String[] args) throws Exception {
        Path genresFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path source = Path.of(args[2], "com", "example", "library", "Genre.java");

        // Removed first, so that a failed build leaves no enum from an earlier one.
        Files.deleteIfExists(source);

        JsonNode genres = read(genresFile);
        var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(Files.readString(schemaFile), InputFormat.JSON);
        List<String> errors = schema.validate(genres).stream()
                .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                .toList();
        if (!errors.isEmpty()) {
            fail(genresFile + " does not match " + schemaFile, errors);
        }
        checkCodes(genresFile, genres);

        Files.createDirectories(source.getParent());
        Files.writeString(source, generate(genres));
        System.out.println("Generated " + genres.size() + " genres in " + source);
    }

    private static JsonNode read(Path file) throws Exception {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException e) {
            fail(file + " is not valid JSON", List.of(e.getMessage()));
            throw e;
        }
    }

    /** What an enum needs and the schema does not say: codes that are distinct Java identifiers. */
    private static void checkCodes(Path file, JsonNode genres) {
        var seen = new HashSet<String>();
        var errors = new ArrayList<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                errors.add("code '" + code + "' cannot be the name of a Java constant");
            } else if (!seen.add(code)) {
                errors.add("code '" + code + "' is used by more than one genre");
            }
        }
        if (!errors.isEmpty()) {
            fail(file + " has unusable codes", errors);
        }
    }

    private static void fail(String reason, List<String> details) {
        System.err.println("ERROR: " + reason);
        details.forEach(detail -> System.err.println("ERROR:   " + detail));
        System.exit(1);
    }

    private static String generate(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    // The schema accepts 12.0 as an integer, hence the conversion.
                    genre.get("shelf").decimalValue().intValueExact(),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : minAge.decimalValue().intValueExact()));
        }
        return """
                package com.example.library;

                import javax.annotation.processing.Generated;

                /** Generated from genres.json by build-tools/GenerateGenres.java. Do not edit. */
                @Generated("GenerateGenres")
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

                    /** Null when the genre has no minimum age. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal, in ASCII whatever the text holds. */
    private static String literal(String text) {
        var out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 32) {
                // Octal: a unicode escape of a line break would be read as a real line break.
                out.append("\\%03o".formatted((int) c));
            } else if (c < 127) {
                out.append(c);
            } else {
                out.append("\\u%04x".formatted((int) c));
            }
        }
        return out.append('"').toString();
    }
}
