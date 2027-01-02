import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.stream.Collectors;

import javax.inject.Inject;
import javax.lang.model.element.Modifier;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;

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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genre catalog against its JSON Schema, then writes the Genre enum from it. */
public abstract class GenerateGenres extends DefaultTask {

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

    @Inject
    public abstract FileSystemOperations getFiles();

    @TaskAction
    public void generate() throws IOException {
        // A failed run must not leave an earlier Genre.java behind.
        getFiles().delete(spec -> spec.delete(getOutputDirectory()));

        File catalog = getCatalog().get().getAsFile();
        JsonNode genres = read(catalog);
        validate(catalog, genres);

        JavaFile.builder(getPackageName().get(), enumOf(catalog, genres))
                .indent("    ")
                .build()
                .writeTo(getOutputDirectory().get().getAsFile().toPath());
    }

    private static JsonNode read(File file) {
        // A repeated key would otherwise silently discard a value.
        JsonMapper mapper = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
        try {
            return mapper.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not readable JSON: " + e.getMessage(), e);
        }
    }

    private void validate(File catalog, JsonNode genres) {
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        var errors = registry.getSchema(read(getSchema().get().getAsFile())).validate(genres);
        if (!errors.isEmpty()) {
            throw new GradleException(catalog + " does not match its schema:\n" + errors.stream()
                    .map(error -> "  at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }
    }

    private static TypeSpec enumOf(File catalog, JsonNode genres) {
        TypeSpec.Builder type = TypeSpec.enumBuilder("Genre")
                .addModifiers(Modifier.PUBLIC)
                .addJavadoc("Generated from catalog/genres.json: do not edit.\n");

        var codes = new HashSet<String>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").stringValue();
            // The schema cannot express this: uniqueItems only compares whole entries.
            if (!codes.add(code)) {
                throw new GradleException(catalog + " declares the genre code " + code + " more than once");
            }
            JsonNode minAge = genre.get("minAge");
            type.addEnumConstant(code, TypeSpec.anonymousClassBuilder("$S, $L, $L, $L",
                    genre.get("label").stringValue(),
                    genre.get("shelf").asInt(),
                    genre.has("restricted") && genre.get("restricted").booleanValue(),
                    minAge == null ? "null" : minAge.asInt()).build());
        }

        MethodSpec.Builder constructor = MethodSpec.constructorBuilder();
        addValue(type, constructor, TypeName.get(String.class), "label");
        addValue(type, constructor, TypeName.INT, "shelf");
        addValue(type, constructor, TypeName.BOOLEAN, "restricted");
        addValue(type, constructor, TypeName.INT.box(), "minAge");
        return type.addMethod(constructor.build()).build();
    }

    /** Adds a field, its constructor parameter and its accessor. */
    private static void addValue(TypeSpec.Builder type, MethodSpec.Builder constructor, TypeName valueType, String name) {
        type.addField(valueType, name, Modifier.PRIVATE, Modifier.FINAL);
        constructor.addParameter(valueType, name).addStatement("this.$N = $N", name, name);
        type.addMethod(MethodSpec.methodBuilder(name)
                .addModifiers(Modifier.PUBLIC)
                .returns(valueType)
                .addStatement("return $N", name)
                .build());
    }
}
