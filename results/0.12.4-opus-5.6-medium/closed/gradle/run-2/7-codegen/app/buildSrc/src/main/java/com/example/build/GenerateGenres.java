package com.example.build;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, then generates the Genre enum from them. */
@CacheableTask
public abstract class GenerateGenres extends DefaultTask {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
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
        validate(genres, file);

        Path output = getOutputDirectory().get().getAsFile().toPath();
        getFileSystem().delete(spec -> spec.delete(output));
        Path directory = Files.createDirectories(output.resolve(getPackageName().get().replace('.', '/')));
        Files.writeString(directory.resolve("Genre.java"), source(genres));
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " cannot be read as JSON: " + e.getMessage(), e);
        }
    }

    private void validate(JsonNode genres, File file) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile()));
        List<Error> errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            throw new GradleException(file + " is not valid against its schema:\n" + errors.stream()
                    .map(error -> "  - " + error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }
        // What the enum needs but the schema cannot express, or might stop guaranteeing.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            if (!SourceVersion.isName(code)) {
                throw new GradleException(file + ": code \"" + code + "\" is not a valid Java constant name");
            }
            if (!codes.add(code)) {
                throw new GradleException(file + ": several genres have the code " + code);
            }
        }
    }

    private String source(JsonNode genres) {
        String constants = genres.valueStream()
                .map(genre -> "    %s(%s, %d, %b, %s)".formatted(
                        genre.get("code").stringValue(),
                        literal(genre.get("label").stringValue()),
                        integer(genre.get("shelf")),
                        genre.has("restricted") && genre.get("restricted").booleanValue(),
                        genre.has("minAge") ? integer(genre.get("minAge")) : "null"))
                .collect(Collectors.joining(",\n"));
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

                    /** The minimum age, or null if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(getPackageName().get(), constants);
    }

    /** JSON Schema also accepts 12.0 as an integer. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** Pure ASCII, so that the result does not depend on the encoding used to compile it. */
    private static String literal(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Not a unicode escape: those are translated before the string is parsed.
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
