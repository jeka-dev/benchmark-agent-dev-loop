import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Generates the source of the Genre enum from a JSON file, once validated against its JSON Schema. */
@JkDep("com.networknt:json-schema-validator:3.0.9") // for the build only: not a dependency of the application
@JkDep("org.slf4j:slf4j-nop:2.0.20") // the validator logs with SLF4J
class GenreGenerator {

    private static final String PACKAGE = "org.example.library.genre";

    private static final String TEMPLATE = """
            package %s;

            /** The genres of the library. Generated from catalog/genres.json by the build: do not edit. */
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

                /** False when the catalog doesn't tell. */
                public boolean isRestricted() {
                    return restricted;
                }

                /** The minimum age of the borrower, or null if there is none. */
                public Integer getMinAge() {
                    return minAge;
                }
            }
            """;

    private final JsonMapper mapper = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
    private final Path genresFile;
    private final Path schemaFile;

    GenreGenerator(Path genresFile, Path schemaFile) {
        this.genresFile = genresFile;
        this.schemaFile = schemaFile;
    }

    void generate(Path sourceDir) {
        JsonNode genres = readJson(genresFile);
        failIfAny(schemaErrors(genres));
        failIfAny(duplicatedCodes(genres));

        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    javaLiteral(genre.get("label").stringValue()),
                    genre.get("shelf").asInt(),
                    genre.path("restricted").asBoolean(false),
                    genre.has("minAge") ? genre.get("minAge").asInt() : "null"));
        }
        write(sourceDir.resolve(PACKAGE.replace('.', '/')).resolve("Genre.java"),
                TEMPLATE.formatted(PACKAGE, String.join(",\n", constants)));
        JkLog.info("Genre enum generated with %s genres.", constants.size());
    }

    private List<String> schemaErrors(JsonNode genres) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(readJson(schemaFile));
        List<String> errors = new ArrayList<>();
        for (Error error : schema.validate(genres)) {
            errors.add("at '" + error.getInstanceLocation() + "': " + error.getMessage());
        }
        return errors;
    }

    /** The schema can't tell that codes are unique, but the constants of an enum must be. */
    private static List<String> duplicatedCodes(JsonNode genres) {
        List<String> errors = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < genres.size(); i++) {
            String code = genres.get(i).get("code").stringValue();
            if (!codes.add(code)) {
                errors.add("at '/" + i + "/code': the code " + code + " is already used by another genre");
            }
        }
        return errors;
    }

    private void failIfAny(List<String> errors) {
        if (!errors.isEmpty()) {
            throw new IllegalStateException(genresFile + " is not valid:\n  - " + String.join("\n  - ", errors));
        }
    }

    private JsonNode readJson(Path file) {
        try {
            return mapper.readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            throw new IllegalStateException(file + " is not well-formed JSON: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }

    private static void write(Path file, String content) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** In ASCII, so that it doesn't depend on the encoding of the compiler. */
    private static String javaLiteral(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                literal.append("\\%03o".formatted((int) c)); // unlike a Unicode escape, can't break the line
            } else if (c > '~') {
                literal.append("\\u%04x".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }
}
