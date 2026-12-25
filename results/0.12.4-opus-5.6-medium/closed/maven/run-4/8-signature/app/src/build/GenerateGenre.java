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
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build tool, not part of the application: validates the genre catalog against its JSON Schema, then
 * generates the Genre enum from it. Run by Maven (see maven-antrun-plugin in pom.xml).
 *
 * <p>Arguments: catalog, schema, root directory of the generated sources.
 */
public class GenerateGenre {

    private static final String PACKAGE = "com.example.library.genre";

    private static final JsonMapper JSON =
            JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

    public static void main(String[] args) throws IOException {
        Path catalog = Path.of(args[0]);
        Path schema = Path.of(args[1]);
        Path target = Path.of(args[2], PACKAGE.split("\\.")).resolve("Genre.java");

        JsonNode genres = read(catalog);
        List<String> problems = validate(genres, read(schema));
        if (!problems.isEmpty()) {
            fail(catalog + " is not valid:\n  - " + String.join("\n  - ", problems));
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, generate(genres));
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException ex) {
            fail("%s is not valid JSON: line %d, column %d: %s".formatted(file,
                    ex.getLocation().getLineNr(), ex.getLocation().getColumnNr(), ex.getOriginalMessage()));
            throw ex;
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schemaNode) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        List<String> problems = new ArrayList<>();
        for (Error error : schema.validate(genres)) {
            problems.add(error.getInstanceLocation() + ": " + error.getMessage());
        }
        if (problems.isEmpty()) {
            // The schema cannot express this, and an enum cannot have twice the same constant
            Set<String> codes = new HashSet<>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    problems.add("code " + code + " is used by several genres");
                }
            }
        }
        return problems;
    }

    private static String generate(JsonNode genres) {
        String constants = genres.valueStream()
                .map(GenerateGenre::constant)
                .collect(Collectors.joining(",\n", "", ";"));
        return """
                package %s;

                /** Generated from the genre catalog by the build: do not edit. */
                public enum Genre {

                %s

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
                """.formatted(PACKAGE, constants);
    }

    private static String constant(JsonNode genre) {
        return "    %s(%s, %d, %b, %s)".formatted(
                genre.get("code").stringValue(),
                stringLiteral(genre.get("label").stringValue()),
                genre.get("shelf").intValue(),
                genre.has("restricted") && genre.get("restricted").booleanValue(),
                genre.has("minAge") ? String.valueOf(genre.get("minAge").intValue()) : "null");
    }

    private static String stringLiteral(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                literal.append("\\%03o".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
