package com.example.library.generator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.SourceVersion;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build tool, not part of the application: validates genres.json and writes the Genre enum from it.
 * Arguments: the data file, its schema and the root directory of the generated sources.
 */
public final class GenreGenerator {

    /** The properties the enum can hold. A new one in the schema must be added here and to the template. */
    private static final Set<String> PROPERTIES = Set.of("code", "label", "shelf", "restricted", "minAge");

    private static final JsonMapper JSON = JsonMapper.builder()
            // Otherwise the last of two identical keys would silently win.
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private GenreGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path data = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path target = Path.of(args[2], "com", "example", "library", "Genre.java");
        try {
            String source = generate(read(data), read(schema));
            Files.createDirectories(target.getParent());
            Files.writeString(target, source);
        } catch (InvalidCatalog e) {
            System.err.println(data + " is not valid:");
            e.reasons.forEach(reason -> System.err.println("  - " + reason));
            System.exit(1);
        }
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            JsonNode node = JSON.readTree(Files.readString(file));
            if (node.isMissingNode()) {
                throw new InvalidCatalog(List.of(file + " is empty"));
            }
            return node;
        } catch (JacksonException e) {
            throw new InvalidCatalog(List.of(file + " cannot be parsed: " + e.getMessage()));
        }
    }

    private static String generate(JsonNode genres, JsonNode schemaNode) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        List<Error> errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            throw new InvalidCatalog(errors.stream()
                    .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .toList());
        }

        var constants = new ArrayList<String>();
        var codes = new HashSet<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // Rules a Java enum imposes, which the schema does not guarantee.
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                throw new InvalidCatalog(List.of("code '" + code + "' cannot name a Java constant"));
            }
            if (!codes.add(code)) {
                throw new InvalidCatalog(List.of("code '" + code + "' is used by more than one genre"));
            }
            for (String property : genre.propertyNames()) {
                if (!PROPERTIES.contains(property)) {
                    throw new InvalidCatalog(List.of("property '" + property + "' is unknown to GenreGenerator"));
                }
            }
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").stringValue()),
                    // The schema accepts 12.0 as an integer, Java does not.
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    genre.has("minAge") ? genre.get("minAge").decimalValue().intValueExact() : "null"));
        }

        return TEMPLATE.replace("/*CONSTANTS*/", String.join(",\n", constants));
    }

    /** A Java string literal. */
    private static String literal(String value) {
        var literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (Character.isISOControl(c)) {
                // Octal, because a unicode escape for a line break would break the source.
                literal.append('\\').append("%03o".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    private static final String TEMPLATE = """
            package com.example.library;

            import javax.annotation.processing.Generated;

            /** The genres of the library. Generated from catalog/genres.json: do not edit. */
            @Generated("com.example.library.generator.GenreGenerator")
            public enum Genre {

            /*CONSTANTS*/;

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

                /** Null when the genre has no age limit. */
                public Integer minAge() {
                    return minAge;
                }
            }
            """;

    private static final class InvalidCatalog extends RuntimeException {

        private final List<String> reasons;

        InvalidCatalog(List<String> reasons) {
            this.reasons = reasons;
        }
    }
}
