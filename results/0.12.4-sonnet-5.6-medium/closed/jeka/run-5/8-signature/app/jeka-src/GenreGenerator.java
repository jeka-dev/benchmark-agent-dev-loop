import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Validates catalog/genres.json against its schema, then generates the Genre enum from it. */
@JkDep("com.networknt:json-schema-validator:3.0.9")
class GenreGenerator {

    private static final String TEMPLATE = """
            package com.example.library;

            /** Generated from catalog/genres.json by the build: do not edit. */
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
            """;

    static void generate(Path catalogDir, Path sourceDir) {
        Path genresFile = catalogDir.resolve("genres.json");
        JsonNode genres = validate(genresFile, catalogDir.resolve("genres.schema.json"));
        List<String> constants = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            // A schema cannot require a property to be unique across the items
            if (!codes.add(code)) {
                throw new IllegalStateException(genresFile + " is not valid: several genres have the code " + code);
            }
            // '$' in the schema pattern lets a trailing line break through
            if (!code.matches("[A-Z][A-Z0-9_]*")) {
                throw new IllegalStateException(genresFile + " is not valid: illegal code '" + code + "'");
            }
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    javaString(genre.get("label").asString()),
                    genre.get("shelf").asInt(),
                    genre.has("restricted") && genre.get("restricted").asBoolean(),
                    genre.has("minAge") ? String.valueOf(genre.get("minAge").asInt()) : "null"));
        }
        JkPathFile.of(sourceDir.resolve("com/example/library/Genre.java"))
                .write(TEMPLATE.formatted(String.join(",\n", constants)));
        JkLog.info("%s genres generated.", constants.size());
    }

    private static JsonNode validate(Path genresFile, Path schemaFile) {
        JsonMapper mapper = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
        JsonNode genres;
        try {
            genres = mapper.readTree(JkPathFile.of(genresFile).readAsString());
        } catch (JacksonException e) {
            throw new IllegalStateException(genresFile + " is not valid JSON: " + e.getMessage(), e);
        }
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(JkPathFile.of(schemaFile).readAsString(), InputFormat.JSON);
        List<Error> errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            String details = errors.stream()
                    .map(error -> "  at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .collect(Collectors.joining("\n"));
            throw new IllegalStateException(genresFile + " does not match " + schemaFile.getFileName() + ":\n" + details);
        }
        return genres;
    }

    /** A Java string literal, in ASCII whatever the value holds. */
    private static String javaString(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20) {
                literal.append("\\%03o".formatted((int) c)); // a unicode escape would break the line
            } else if (c < 0x7f) {
                literal.append(c);
            } else {
                literal.append("\\u%04x".formatted((int) c));
            }
        }
        return literal.append('"').toString();
    }
}
