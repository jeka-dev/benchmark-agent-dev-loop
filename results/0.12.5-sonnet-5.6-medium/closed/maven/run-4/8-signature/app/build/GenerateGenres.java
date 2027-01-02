import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.lang.model.SourceVersion;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task run by Maven (see pom.xml): validates genres.json against its JSON Schema and generates the source of the
 * Genre enum from it.
 *
 * <p>Arguments: genres file, schema file, directory for the generated sources.
 */
public class GenerateGenres {

    private static final JsonMapper JSON = JsonMapper.builder()
            // Otherwise the last of two identical keys, or anything after the array, would be silently accepted or lost.
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path source = Path.of(args[2]).resolve("com/example/library/Genre.java");

        // Removed first, so that the enum of an earlier build never survives a failed one.
        Files.deleteIfExists(source);

        JsonNode genres = read(genresFile);
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(schemaFile));
        List<String> errors = new ArrayList<>(schema.validate(genres).stream()
                .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                .toList());
        if (errors.isEmpty()) {
            errors.addAll(codeErrors(genres));
        }
        if (!errors.isEmpty()) {
            fail(genresFile + " is not valid:\n  " + String.join("\n  ", errors));
        }

        Files.createDirectories(source.getParent());
        Files.writeString(source, generate(genres), StandardCharsets.UTF_8);
        System.out.println("Generated " + genres.size() + " genres in " + source);
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            fail(file + " is not valid JSON, line " + e.getLocation().getLineNr() + ", column "
                    + e.getLocation().getColumnNr() + ": " + e.getOriginalMessage());
            return null;
        }
    }

    private static void fail(String reason) {
        System.err.println(reason);
        System.exit(1);
    }

    /** What the schema cannot express or guarantee: each code must be usable as a constant, and only once. */
    private static List<String> codeErrors(JsonNode genres) {
        List<String> errors = new ArrayList<>();
        Set<String> codes = new LinkedHashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                errors.add("code " + literal(code) + " cannot be the name of a Java constant");
            } else if (!codes.add(code)) {
                errors.add("code " + code + " is used by more than one genre");
            }
        }
        return errors;
    }

    private static String generate(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            JsonNode minAge = genre.get("minAge");
            JsonNode restricted = genre.get("restricted");
            // intValueExact, because JSON Schema also accepts 12.0 as an integer.
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").asString(),
                    literal(genre.get("label").asString()),
                    genre.get("shelf").decimalValue().intValueExact(),
                    restricted != null && restricted.asBoolean(),
                    minAge == null ? "null" : Integer.toString(minAge.decimalValue().intValueExact())));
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

                    public String getLabel() {
                        return label;
                    }

                    public int getShelf() {
                        return shelf;
                    }

                    public boolean isRestricted() {
                        return restricted;
                    }

                    /** Null if the genre has no minimum age. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal for any text. */
    private static String literal(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (Character.isISOControl(c)) {
                // Octal: a unicode escape of a line break would be applied before the literal is read.
                out.append('\\').append(String.format("%03o", (int) c));
            } else if (Character.isSurrogate(c)) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.append('"').toString();
    }
}
