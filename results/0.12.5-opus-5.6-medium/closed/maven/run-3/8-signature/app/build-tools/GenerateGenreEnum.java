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
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build step, run by Maven straight from this source file (see pom.xml): validates the genres
 * against their JSON Schema, then generates the Genre enum.
 *
 * <p>Arguments: genres file, schema file, output source directory.
 */
public class GenerateGenreEnum {

    private static final String PACKAGE = "com.example.library.genre";

    private static final JsonMapper JSON =
            JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path output = Path.of(args[2], PACKAGE.split("\\.")).resolve("Genre.java");

        JsonNode genres = read(genresFile);
        List<String> problems = validate(genres, read(schemaFile));
        if (!problems.isEmpty()) {
            fail(genresFile + " is not valid:\n  - " + String.join("\n  - ", problems));
        }

        String source = generate(genres);
        // Leave an up-to-date file alone, so as not to trigger a recompilation
        if (!Files.exists(output) || !Files.readString(output).equals(source)) {
            Files.createDirectories(output.getParent());
            Files.writeString(output, source);
        }
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException e) {
            fail(file + " is not well-formed JSON, line " + e.getLocation().getLineNr() + ": " + e.getOriginalMessage());
            throw e;
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schema) {
        List<String> problems = new ArrayList<>();
        for (Error error : SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres)) {
            problems.add(error.getInstanceLocation() + ": " + error.getMessage());
        }
        if (problems.isEmpty()) {
            // The schema cannot express this, but two constants cannot have the same name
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
                .map(genre -> "    %s(%s, %d, %b, %s)".formatted(
                        genre.get("code").stringValue(),
                        javaString(genre.get("label").stringValue()),
                        integer(genre.get("shelf")),
                        genre.has("restricted") && genre.get("restricted").booleanValue(),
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

                    /** Minimum age of the borrower, or null if there is none. */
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

    private static String javaString(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal, because Java reads unicode escapes of line breaks as actual line breaks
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
