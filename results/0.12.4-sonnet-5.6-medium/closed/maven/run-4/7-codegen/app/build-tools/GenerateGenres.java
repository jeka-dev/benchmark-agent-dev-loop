import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Build task, run by Maven: validates the genres against their JSON Schema and generates the Genre enum.
 *
 * <p>Arguments: genres file, schema file, Java file to write.
 */
public class GenerateGenres {

    private static final Pattern CONSTANT_NAME = Pattern.compile("[A-Z][A-Z0-9_]*");

    public static void main(String[] args) throws IOException {
        Path data = Path.of(args[0]);
        String json = Files.readString(data);
        // Parsed first, to report a syntax error with its position rather than a stack trace.
        JsonNode genres = parse(data, json);
        validate(data, json, Files.readString(Path.of(args[1])));

        Path output = Path.of(args[2]);
        Files.createDirectories(output.getParent());
        Files.writeString(output, generate(data, genres), StandardCharsets.UTF_8);
    }

    private static JsonNode parse(Path data, String json) {
        try {
            return new JsonMapper().readTree(json);
        } catch (JacksonException e) {
            fail(data, List.of("line " + e.getLocation().getLineNr() + ", column " + e.getLocation().getColumnNr()
                    + ": " + e.getOriginalMessage()));
            throw e; // not reached: fail() ends the process
        }
    }

    private static void validate(Path data, String json, String schema) {
        var errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema, InputFormat.JSON)
                .validate(json, InputFormat.JSON);
        if (!errors.isEmpty()) {
            fail(data, errors.stream()
                    .map(e -> "at " + (e.getInstanceLocation().toString().isEmpty() ? "the root" : e.getInstanceLocation())
                            + ": " + e.getMessage())
                    .toList());
        }
    }

    private static String generate(Path data, JsonNode genres) {
        var constants = new ArrayList<String>();
        var codes = new HashSet<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // The schema cannot require unique codes, and its pattern accepts a trailing line break.
            if (!CONSTANT_NAME.matcher(code).matches()) {
                fail(data, List.of("code " + literal(code) + " is not a valid constant name"));
            }
            if (!codes.add(code)) {
                fail(data, List.of("code " + code + " is used by more than one genre"));
            }
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    code,
                    literal(genre.get("label").stringValue()),
                    genre.get("shelf").decimalValue().intValueExact(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    minAge == null ? "null" : minAge.decimalValue().intValueExact()));
        }
        return """
                package com.example.library;

                /** Generated from catalog/genres.json by build-tools/GenerateGenres.java. Do not edit. */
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

                    /** Null if there is no minimum age. */
                    public Integer minAge() {
                        return minAge;
                    }
                }
                """.formatted(String.join(",\n", constants));
    }

    /** A Java string literal, in ASCII only. */
    private static String literal(String value) {
        var out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c >= ' ' && c < 127) {
                out.append(c);
            } else if (c > 127) {
                out.append("\\u%04x".formatted((int) c));
            } else {
                // Octal, because a unicode escape for a line break would end the literal.
                out.append("\\%03o".formatted((int) c));
            }
        }
        return out.append('"').toString();
    }

    private static void fail(Path data, List<String> reasons) {
        System.err.println(data + " is not valid:");
        reasons.forEach(reason -> System.err.println("  - " + reason));
        System.exit(1);
    }
}
