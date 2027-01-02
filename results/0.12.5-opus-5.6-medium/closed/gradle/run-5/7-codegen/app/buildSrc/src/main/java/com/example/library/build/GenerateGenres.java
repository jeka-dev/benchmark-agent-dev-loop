package com.example.library.build;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.lang.model.SourceVersion;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema and generates the {@code Genre} enum from them. */
public abstract class GenerateGenres extends DefaultTask {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getGenres();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchema();

    @Input
    public abstract Property<String> getPackageName();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @Inject
    protected abstract FileSystemOperations getFiles();

    @TaskAction
    public void generate() throws IOException {
        Path file = getGenres().get().getAsFile().toPath();
        JsonNode genres = read(file);
        List<String> problems = validate(genres);
        if (problems.isEmpty()) {
            problems = checkCodes(genres);
        }
        if (!problems.isEmpty()) {
            throw new GradleException(file + " is not valid:\n"
                    + problems.stream().map(problem -> "  - " + problem).collect(Collectors.joining("\n")));
        }

        getFiles().delete(spec -> spec.delete(getOutputDirectory()));
        Path directory = getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/'));
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), source(genres), StandardCharsets.UTF_8);
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readAllBytes(file));
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private List<String> validate(JsonNode genres) throws IOException {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile().toPath()));
        return schema.validate(genres).stream().map(Error::toString).toList();
    }

    /** Checks what the enum needs and the schema does not guarantee. */
    private static List<String> checkCodes(JsonNode genres) {
        List<String> problems = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!SourceVersion.isName(code) || code.contains(".")) {
                problems.add("code " + literal(code) + " is not a valid Java constant name");
            } else if (!codes.add(code)) {
                problems.add("code " + code + " is used by several genres");
            }
        }
        return problems;
    }

    private String source(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").asString(),
                    literal(genre.get("label").asString()),
                    integer(genre.get("shelf")),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : integer(minAge)));
        }
        return """
                package %s;

                /** Generated from %s by the build: do not edit. */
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

                    /** The minimum age of the readers, or null when there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(
                        getPackageName().get(),
                        getGenres().get().getAsFile().getName(),
                        String.join(",\n", constants));
    }

    /** JSON Schema also accepts integers written like 12.0. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** Writes a Java string literal in plain ASCII. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Not a unicode escape: those are translated before the literal is parsed
                literal.append("\\%03o".formatted((int) c));
            } else if (c > '~') {
                literal.append("\\u%04x".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }
}
