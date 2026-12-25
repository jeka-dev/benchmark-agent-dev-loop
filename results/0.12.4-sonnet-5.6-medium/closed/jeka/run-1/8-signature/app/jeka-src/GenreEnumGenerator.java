import com.networknt.schema.Error;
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

/** Validates 'genres.json' against its schema, then generates the source of the 'Genre' enum from it. */
@JkDep("com.networknt:json-schema-validator:3.0.9")
@JkDep("org.slf4j:slf4j-nop:2.0.17")   // silences the warnings of the validator about logging
class GenreEnumGenerator {

    private static final String PACKAGE = "com.example.library";

    // Rejects what would otherwise be silently ignored: a property set twice, or content after the document
    private final JsonMapper mapper = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    void generate(Path genresFile, Path schemaFile, Path sourceDir) {
        JsonNode genres = read(genresFile);
        validate(genres, read(schemaFile), genresFile);
        Path target = sourceDir.resolve(PACKAGE.replace('.', '/')).resolve("Genre.java");
        JkPathFile.of(target).write(source(genres));
        JkLog.info("%s genres generated.", genres.size());
    }

    private JsonNode read(Path file) {
        try {
            return mapper.readTree(JkPathFile.of(file).readAsString());
        } catch (JacksonException e) {
            throw new IllegalStateException(file + " is not valid JSON: " + e.getMessage());
        }
    }

    private static void validate(JsonNode genres, JsonNode schema, Path genresFile) {
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres);
        List<String> reasons = new ArrayList<>(errors.stream()
                .map(error -> "at '" + error.getInstanceLocation() + "': " + error.getMessage())
                .toList());
        // The schema can't express this, and two constants of an enum can't have the same name
        if (reasons.isEmpty()) {
            Set<String> codes = new HashSet<>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    reasons.add("the code " + code + " is used by several genres");
                }
            }
        }
        if (!reasons.isEmpty()) {
            throw new IllegalStateException(genresFile + " is not valid:\n  " + String.join("\n  ", reasons));
        }
    }

    private static String source(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").booleanValue();
            // 'intValue' of the decimal value, as the schema also accepts an integer written as 18.0
            String minAge = genre.has("minAge")
                    ? String.valueOf(genre.get("minAge").decimalValue().intValueExact())
                    : "null";
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").decimalValue().intValueExact(),
                    restricted,
                    minAge));
        }
        return """
                // Generated from catalog/genres.json by the build. Don't edit.
                package %s;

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

                    /** Null when there is no age limit. */
                    public Integer minAge() {
                        return minAge;
                    }
                }
                """.formatted(PACKAGE, String.join(",\n", constants));
    }

    /** A Java string literal, in ASCII so that it doesn't depend on the encoding used by the compiler. */
    private static String literal(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                result.append('\\').append(c);
            } else if (c < 0x20) {
                result.append("\\%03o".formatted((int) c));   // a unicode escape would break the literal
            } else if (c < 0x7f) {
                result.append(c);
            } else {
                result.append("\\u%04x".formatted((int) c));
            }
        }
        return result.append('"').toString();
    }
}
