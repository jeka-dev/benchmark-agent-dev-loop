import com.networknt.schema.Error;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build-time tool, run by the generate-genres step of pom.xml and not part of the application:
 * validates the genres against their JSON Schema, then generates the Genre enum from them.
 *
 * <p>Arguments: genres file, schema file, root directory of the generated sources.
 */
public class GenreGenerator {

    private static final String PACKAGE = "com.example.library.genre";
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        JsonNode genres = read(genresFile);

        List<String> problems = validate(genres, read(Path.of(args[1])));
        if (!problems.isEmpty()) {
            fail(genresFile + " is not valid:\n  - " + String.join("\n  - ", problems));
        }

        Path target = Path.of(args[2], PACKAGE.split("\\.")).resolve("Genre.java");
        String source = generate(genres);
        // Leave an up-to-date file alone, so that it does not trigger a recompilation.
        if (!Files.exists(target) || !Files.readString(target).equals(source)) {
            Files.createDirectories(target.getParent());
            Files.writeString(target, source);
        }
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            fail(file + " is not valid JSON: " + e.getMessage());
            throw e;
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schema) {
        List<String> problems = new ArrayList<>();
        for (Error error : SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema).validate(genres)) {
            problems.add(error.toString());
        }
        if (problems.isEmpty()) {
            // The schema only forbids identical genres, but a code can name only one constant.
            Set<String> codes = new HashSet<>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    problems.add("several genres have the code " + code);
                }
            }
        }
        return problems;
    }

    private static String generate(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    integer(genre.get("shelf")),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : integer(minAge)));
        }
        return """
                package %s;

                /** Generated from catalog/genres.json by GenreGenerator: do not edit. */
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

    /** For JSON Schema 12.0 is an integer too. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    private static String literal(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                default -> {
                    if (Character.isISOControl(c) || Character.isSurrogate(c)) {
                        out.append("\\u%04x".formatted((int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
