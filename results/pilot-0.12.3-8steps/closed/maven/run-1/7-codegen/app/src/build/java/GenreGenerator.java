import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build tool, not part of the application: validates the genres against their JSON Schema and
 * generates the Genre enum from them. Run by the "generate-genres" execution in pom.xml.
 *
 * <p>Arguments: genres file, schema file, Java file to generate.
 */
public class GenreGenerator {

    private static final String TEMPLATE = """
            package com.example.library;

            /** Generated from %s during the build: do not edit. */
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

                /** The minimum age of the borrower, or null if there is none. */
                public Integer getMinAge() {
                    return minAge;
                }
            }
            """;

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    public static void main(String[] args) throws IOException {
        Path genresFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        Path output = Path.of(args[2]);
        try {
            JsonNode genres = read(genresFile);
            validate(genres, read(schemaFile), genresFile);
            writeIfChanged(output, generate(genres, genresFile));
        } catch (InvalidFileException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            throw new InvalidFileException(file + " is not valid JSON: " + e.getMessage());
        }
    }

    private static void validate(JsonNode genres, JsonNode schema, Path genresFile) {
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres);
        if (!errors.isEmpty()) {
            throw new InvalidFileException(genresFile + " does not match its schema:\n" + errors.stream()
                    .map(error -> "  - " + error)
                    .collect(Collectors.joining("\n")));
        }
        // The schema cannot express this: its uniqueItems only rejects genres that are entirely equal.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!codes.add(code)) {
                throw new InvalidFileException(genresFile + " has several genres with the code " + code);
            }
        }
    }

    private static String generate(JsonNode genres, Path genresFile) {
        String constants = genres.valueStream()
                .map(GenreGenerator::constant)
                .collect(Collectors.joining(",\n"));
        return TEMPLATE.formatted(genresFile.getFileName(), constants);
    }

    private static String constant(JsonNode genre) {
        return "    %s(%s, %d, %b, %s)".formatted(
                genre.get("code").stringValue(),
                stringLiteral(genre.get("label").stringValue()),
                genre.get("shelf").intValue(),
                genre.path("restricted").booleanValue(false),
                genre.has("minAge") ? genre.get("minAge").intValue() : "null");
    }

    /** A Java literal in plain ASCII, so that it does not depend on the encoding of the sources. */
    private static String stringLiteral(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal: the compiler would read a Unicode escape as an actual line break.
                literal.append("\\%03o".formatted((int) c));
            } else if (c > '~') {
                literal.append("\\u%04x".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    /** Leaves an up-to-date file alone, to not trigger a needless recompilation. */
    private static void writeIfChanged(Path file, String content) throws IOException {
        if (!Files.exists(file) || !Files.readString(file).equals(content)) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content);
        }
    }

    private static class InvalidFileException extends RuntimeException {

        InvalidFileException(String message) {
            super(message);
        }
    }
}
