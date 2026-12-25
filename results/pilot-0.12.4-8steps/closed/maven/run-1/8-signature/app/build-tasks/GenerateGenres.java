import com.networknt.schema.Schema;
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
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task: validates genres.json against its JSON Schema, then generates the Genre enum from it.
 * Run from source by the generate-genres execution in pom.xml; not part of the application.
 *
 * <p>Arguments: genres file, schema file, output source directory.
 */
public class GenerateGenres {

    private static final String PACKAGE = "com.example.library.genre";

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path output = Path.of(args[2]).resolve(PACKAGE.replace('.', '/')).resolve("Genre.java");

        JsonNode genres = read(genresFile);
        List<String> problems = validate(genres, read(schemaFile));
        if (!problems.isEmpty()) {
            fail(genresFile + " is not valid:\n  - " + String.join("\n  - ", problems));
        }
        Files.createDirectories(output.getParent());
        Files.writeString(output, generate(genres));
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            fail(file + " is not well-formed JSON: " + e.getMessage());
            throw e;
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schemaNode) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        List<String> problems = new ArrayList<>();
        schema.validate(genres).forEach(error ->
                problems.add(error.getInstanceLocation() + ": " + error.getMessage()));
        if (problems.isEmpty()) {
            // JSON Schema cannot express this, and an enum cannot have the same constant twice
            Set<String> codes = new HashSet<>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    problems.add("the code " + code + " is used by several genres");
                }
            }
        }
        return problems;
    }

    private static String generate(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").asInt(),
                    genre.path("restricted").asBoolean(false),
                    genre.has("minAge") ? genre.get("minAge").asInt() : "null"));
        }
        return """
                package %s;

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

                    public String getLabel() {
                        return label;
                    }

                    public int getShelf() {
                        return shelf;
                    }

                    public boolean isRestricted() {
                        return restricted;
                    }

                    /** The minimum age, or null if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(PACKAGE, String.join(",\n", constants));
    }

    /** A Java string literal in plain ASCII, so that it does not depend on the source encoding. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> literal.append("\\\"");
                case '\\' -> literal.append("\\\\");
                case '\n' -> literal.append("\\n");
                case '\r' -> literal.append("\\r");
                default -> literal.append(c >= ' ' && c <= '~' ? String.valueOf(c) : "\\u%04x".formatted((int) c));
            }
        }
        return literal.append('"').toString();
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
