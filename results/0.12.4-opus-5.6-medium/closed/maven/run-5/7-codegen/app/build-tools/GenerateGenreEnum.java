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
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build-time tool, run from source by the Maven build: validates the genres against their JSON Schema,
 * then generates the Genre enum. Arguments: genres file, schema file, output directory.
 */
public class GenerateGenreEnum {

    private static final String PACKAGE = "com.example.library.genre";

    private static final JsonMapper JSON =
            JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path outputDirectory = Path.of(args[2]);
        try {
            JsonNode genres = read(genresFile);
            List<String> problems = validate(genres, read(schemaFile));
            if (!problems.isEmpty()) {
                throw new InvalidFileException(genresFile + " is not valid:\n  - " + String.join("\n  - ", problems));
            }
            Path source = outputDirectory.resolve(PACKAGE.replace('.', '/')).resolve("Genre.java");
            Files.createDirectories(source.getParent());
            Files.writeString(source, generate(genres));
        } catch (InvalidFileException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file));
        } catch (JacksonException e) {
            throw new InvalidFileException(file + " is not well-formed JSON: " + e.getMessage());
        }
    }

    private static List<String> validate(JsonNode genres, JsonNode schemaNode) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        List<String> problems = new ArrayList<>(schema.validate(genres).stream().map(Error::toString).toList());
        if (problems.isEmpty()) {
            // The schema cannot express this, and the enum could not compile.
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
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").intValue(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    genre.has("minAge") ? genre.get("minAge").intValue() : "null"));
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

                    /** Returns the minimum age of the readers, or null when there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(PACKAGE, String.join(",\n", constants));
    }

    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal: javac would turn a unicode escape into a raw line break inside the literal.
                literal.append("\\%03o".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    private static class InvalidFileException extends RuntimeException {

        InvalidFileException(String message) {
            super(message);
        }
    }
}
