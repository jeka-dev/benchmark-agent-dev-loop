package com.example.build;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
import java.io.IOException;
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
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, then generates the {@code Genre} enum from them. */
@CacheableTask
public abstract class GenerateGenres extends DefaultTask {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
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
    protected abstract FileSystemOperations getFileSystem();

    @TaskAction
    void generate() throws IOException {
        File file = getGenres().get().getAsFile();
        JsonNode genres = read(file);
        List<String> problems = validate(genres);
        if (problems.isEmpty()) {
            problems = checkCodes(genres);
        }
        if (!problems.isEmpty()) {
            throw new GradleException(file + " is not valid:\n"
                    + problems.stream().map(problem -> "  - " + problem).collect(Collectors.joining("\n")));
        }

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path source = getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/')).resolve("Genre.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, source(genres));
    }

    private List<String> validate(JsonNode genres) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile()));
        List<String> problems = new ArrayList<>();
        for (Error error : schema.validate(genres)) {
            problems.add(error.toString());
        }
        return problems;
    }

    /** What the schema cannot express, but an enum requires. */
    private static List<String> checkCodes(JsonNode genres) {
        List<String> problems = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!SourceVersion.isName(code) || code.contains(".")) {
                problems.add("the code " + literal(code) + " cannot be the name of a Java constant");
            }
            if (!codes.add(code)) {
                problems.add("several genres have the code " + literal(code));
            }
        }
        return problems;
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException("Cannot read " + file + ": " + e.getMessage(), e);
        }
    }

    private String source(JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %s, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    integer(genre.get("shelf")),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : integer(minAge)));
        }
        return """
                package %s;

                /** Generated from genres.json by the build: do not edit. */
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

                    /** The minimum age of the readers, or null if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(getPackageName().get(), String.join(",\n", constants));
    }

    /** JSON Schema also takes 12.0 for an integer. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** A Java string literal in plain ASCII, whatever the characters of the value. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal, as a Unicode escape for a line break would really break the line.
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
