import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.file.JkPathTree;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.lang.model.SourceVersion;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Validates the genre catalog against its schema, and generates the 'Genre' enum from it. */
@JkDep("com.networknt:json-schema-validator:3.0.9")
class GenreGenerator {

    /** Reads strictly: by default, duplicated keys and content following the document are silently ignored. */
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    static void generate(Path catalog, Path schemaFile, Path sourceDir) {
        JsonNode genres = read(catalog);
        validate(genres, read(schemaFile), catalog);
        List<String> constants = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            // The schema only rejects entries that are entirely identical
            if (!codes.add(code)) {
                throw new IllegalStateException(catalog + " is not valid: code " + code + " is used twice");
            }
            if (!SourceVersion.isIdentifier(code) || SourceVersion.isKeyword(code)) {
                throw new IllegalStateException(catalog + " is not valid: code '" + code + "' is not a Java name");
            }
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").asString()),
                    genre.get("shelf").asInt(),
                    restricted != null && restricted.asBoolean(),
                    minAge == null ? "null" : String.valueOf(minAge.asInt())));
        }
        JkPathTree.of(sourceDir).createIfNotExists().deleteContent();
        JkPathFile.of(sourceDir.resolve("com/example/library/Genre.java"))
                .write(TEMPLATE.formatted(String.join(",\n", constants)));
        JkLog.info("%s genres generated.", constants.size());
    }

    private static JsonNode read(Path file) {
        try {
            return MAPPER.readTree(JkPathFile.of(file).readAsString());
        } catch (RuntimeException e) {
            throw new IllegalStateException("Cannot read " + file + ": " + e.getMessage(), e);
        }
    }

    private static void validate(JsonNode genres, JsonNode schemaNode, Path catalog) {
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        Schema schema = registry.getSchema(schemaNode.toString(), InputFormat.JSON);
        var errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            throw new IllegalStateException(catalog + " is not valid:" + errors.stream()
                    .map(error -> "\n  at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .collect(Collectors.joining()));
        }
    }

    private static String literal(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                result.append('\\').append(c);
            } else if (c < ' ') {
                result.append("\\%03o".formatted((int) c));
            } else {
                result.append(c);
            }
        }
        return result.append('"').toString();
    }

    private static final String TEMPLATE = """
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

                /** Null when there is no minimum age. */
                public Integer getMinAge() {
                    return minAge;
                }
            }
            """;
}
