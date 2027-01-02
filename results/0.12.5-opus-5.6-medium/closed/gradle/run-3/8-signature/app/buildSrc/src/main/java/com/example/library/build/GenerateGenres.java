package com.example.library.build;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, and generates the {@code Genre} enum from them. */
public abstract class GenerateGenres extends DefaultTask {

    private static final String TEMPLATE = """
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

                /** Returns the minimum age, or null if there is none. */
                public Integer getMinAge() {
                    return minAge;
                }
            }
            """;

    @InputFile
    @PathSensitive(PathSensitivity.NAME_ONLY)
    public abstract RegularFileProperty getGenres();

    @InputFile
    @PathSensitive(PathSensitivity.NAME_ONLY)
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
        validate(file, genres);

        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            constants.add(constant(genre));
        }
        String source = TEMPLATE.formatted(getPackageName().get(), file.getName(), String.join(",\n", constants));

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        Path directory = getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/'));
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), source, StandardCharsets.UTF_8);
    }

    private static JsonNode read(File file) {
        try {
            return JsonMapper.shared().readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private void validate(File file, JsonNode genres) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile()));
        List<String> problems = new ArrayList<>();
        for (Error error : schema.validate(genres)) {
            problems.add(error.toString());
        }
        if (problems.isEmpty()) {
            // The schema only refuses identical genres, but two constants cannot share a name either.
            Set<String> codes = new HashSet<>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    problems.add("several genres have the code " + code);
                }
            }
        }
        if (!problems.isEmpty()) {
            throw new GradleException(problems.stream()
                    .collect(Collectors.joining("\n  - ", file + " is not valid:\n  - ", "")));
        }
    }

    private static String constant(JsonNode genre) {
        JsonNode restricted = genre.get("restricted");
        JsonNode minAge = genre.get("minAge");
        return "    %s(%s, %d, %b, %s)".formatted(
                genre.get("code").stringValue(),
                literal(genre.get("label").stringValue()),
                integer(genre.get("shelf")),
                restricted != null && restricted.booleanValue(),
                minAge == null ? "null" : String.valueOf(integer(minAge)));
    }

    /** Also accepts the likes of 12.0, an integer as far as JSON Schema is concerned. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** Writes a Java string literal in plain ASCII, whatever the text holds. */
    private static String literal(String text) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Octal, because Unicode escapes are replaced before the literal is read.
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
