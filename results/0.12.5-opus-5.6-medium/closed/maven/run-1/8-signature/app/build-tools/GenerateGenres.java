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
import javax.lang.model.SourceVersion;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven (see pom.xml): validates the genres against their JSON Schema, then generates the
 * {@code Genre} enum from them. Anything wrong is explained on the standard error, with a non-zero exit code.
 *
 * <p>Arguments: genres file, schema file, root directory of the generated sources.
 */
public class GenerateGenres {

    private static final String PACKAGE = "com.example.library.genre";

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        JsonNode schema = read(Path.of(args[1]));
        JsonNode genres = read(genresFile);

        List<String> problems = validate(genres, schema);
        if (problems.isEmpty()) {
            problems = checkCodes(genres);
        }
        if (!problems.isEmpty()) {
            fail(genresFile + " is not valid:\n  - " + String.join("\n  - ", problems));
        }

        Path target = Path.of(args[2], PACKAGE.split("\\.")).resolve("Genre.java");
        String source = generate(genres);
        // Leaving an up-to-date file alone avoids a needless recompilation.
        if (!Files.exists(target) || !Files.readString(target).equals(source)) {
            Files.createDirectories(target.getParent());
            Files.writeString(target, source);
        }
    }

    private static JsonNode read(Path file) {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException e) {
            fail("%s is not valid JSON: line %d, column %d: %s".formatted(
                    file, e.getLocation().getLineNr(), e.getLocation().getColumnNr(), e.getOriginalMessage()));
            throw e;
        } catch (IOException e) {
            fail("Cannot read " + file + ": " + e);
            throw new AssertionError(e);
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schemaNode) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        return schema.validate(genres).stream()
                .map(error -> (error.getInstanceLocation() + ": " + error.getMessage()).replaceFirst("^: ", "(root): "))
                .toList();
    }

    /** What the schema cannot express, but a Java enum requires. */
    private static List<String> checkCodes(JsonNode genres) {
        List<String> problems = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < genres.size(); i++) {
            String code = genres.get(i).get("code").stringValue();
            if (!SourceVersion.isName(code)) {
                problems.add("/" + i + "/code: " + literal(code) + " is not a valid Java constant name");
            } else if (!codes.add(code)) {
                problems.add("/" + i + "/code: " + code + " is already used by another genre");
            }
        }
        return problems;
    }

    private static String generate(JsonNode genres) {
        String constants = genres.valueStream()
                .map(genre -> "    %s(%s, %d, %b, %s)".formatted(
                        genre.get("code").stringValue(),
                        literal(genre.get("label").stringValue()),
                        integer(genre.get("shelf")),
                        genre.path("restricted").asBoolean(false),
                        genre.has("minAge") ? integer(genre.get("minAge")) : "null"))
                .collect(Collectors.joining(",\n"));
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

                    /** The minimum age of the borrower, or {@code null} if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(PACKAGE, constants);
    }

    /** JSON Schema also accepts 12.0 as an integer. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** A Java string literal, in ASCII only so that it does not depend on any encoding. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Not a unicode escape: the compiler would turn it into an actual line break.
                literal.append("\\%03o".formatted((int) c));
            } else if (c > '~') {
                literal.append("\\u%04x".formatted((int) c));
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
