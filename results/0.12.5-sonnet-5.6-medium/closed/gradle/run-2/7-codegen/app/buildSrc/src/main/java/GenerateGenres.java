import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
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

/** Validates the genre catalog against its JSON Schema, and generates the {@code Genre} enum from it. */
public abstract class GenerateGenres extends DefaultTask {

    // Duplicate keys and trailing content would otherwise be silently ignored.
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getCatalog();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSchema();

    @Input
    public abstract Property<String> getPackageName();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @TaskAction
    public void generate() throws IOException {
        Path catalog = getCatalog().get().getAsFile().toPath();
        JsonNode genres = read(catalog);
        validate(catalog, genres);

        Path directory = getOutputDirectory().get().getAsFile().toPath()
                .resolve(getPackageName().get().replace('.', '/'));
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("Genre.java"), source(genres), StandardCharsets.UTF_8);
    }

    private static JsonNode read(Path file) throws IOException {
        try {
            return JSON.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private void validate(Path catalog, JsonNode genres) throws IOException {
        var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile().toPath()));
        List<String> problems = new ArrayList<>();
        for (Error error : schema.validate(genres)) {
            problems.add(error.getInstanceLocation() + ": " + error.getMessage());
        }
        // A schema cannot require a property to be unique, but two enum constants cannot share a name.
        if (problems.isEmpty()) {
            var codes = new HashSet<String>();
            for (JsonNode genre : genres) {
                String code = genre.get("code").stringValue();
                if (!codes.add(code)) {
                    problems.add("code " + code + " is used by more than one genre");
                }
            }
        }
        if (!problems.isEmpty()) {
            throw new GradleException(catalog + " is not valid:\n - " + String.join("\n - ", problems));
        }
    }

    private String source(JsonNode genres) {
        var constants = new ArrayList<String>();
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            constants.add("    %s(%s, %d, %b, %s)".formatted(
                    genre.get("code").stringValue(),
                    literal(genre.get("label").stringValue()),
                    // The schema also accepts integers written as 12.0.
                    genre.get("shelf").decimalValue().intValueExact(),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? "null" : minAge.decimalValue().intValueExact()));
        }
        return """
                // Generated from the genre catalog by the build. Do not edit.
                package %s;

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

                    /** The minimum age of a reader, or null if there is none. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(getPackageName().get(), String.join(",\n", constants));
    }

    /** A Java string literal for any text. */
    private static String literal(String text) {
        return text.chars()
                .mapToObj(c -> switch (c) {
                    case '"' -> "\\\"";
                    case '\\' -> "\\\\";
                    // Octal, because a unicode escape for a line break would break the source.
                    default -> Character.isISOControl(c) ? "\\%03o".formatted(c) : Character.toString(c);
                })
                .collect(Collectors.joining("", "\"", "\""));
    }
}
