package com.example.library.build;

import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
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

/** Validates the genres against their JSON Schema, and generates the {@code Genre} enum from them. */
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

    @TaskAction
    public void generate() throws IOException {
        File file = getGenres().get().getAsFile();
        JsonNode genres = read(file);
        validate(file, genres, read(getSchema().get().getAsFile()));
        JavaFile.builder(getPackageName().get(), genreEnum(genres))
                .addFileComment("Generated from $L, do not edit.", file.getName())
                .indent("    ")
                .build()
                .writeTo(getOutputDirectory().get().getAsFile().toPath());
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private static void validate(File file, JsonNode genres, JsonNode schema) {
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(genres);
        if (!errors.isEmpty()) {
            throw new GradleException(errors.stream()
                    .map(error -> "  - at '" + error.getInstanceLocation() + "': " + error.getMessage())
                    .collect(Collectors.joining("\n", file + " does not comply with its schema:\n", "")));
        }
        // JSON Schema cannot express that a single property is unique among the items.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                throw new GradleException(file + " has several genres with the code " + code);
            }
        }
    }

    private static TypeSpec genreEnum(JsonNode genres) {
        TypeSpec.Builder type = TypeSpec.enumBuilder("Genre").addModifiers(Modifier.PUBLIC);
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            type.addEnumConstant(genre.get("code").asString(), TypeSpec.anonymousClassBuilder("$S, $L, $L, $L",
                    genre.get("label").asString(),
                    integer(genre.get("shelf")),
                    restricted != null && restricted.asBoolean(),
                    integer(genre.get("minAge"))).build());
        }
        MethodSpec.Builder constructor = MethodSpec.constructorBuilder();
        addProperty(type, constructor, TypeName.get(String.class), "label", "getLabel", null);
        addProperty(type, constructor, TypeName.INT, "shelf", "getShelf", null);
        addProperty(type, constructor, TypeName.BOOLEAN, "restricted", "isRestricted", null);
        addProperty(type, constructor, TypeName.get(Integer.class), "minAge", "getMinAge",
                "Returns the minimum age, or null if there is none.");
        return type.addMethod(constructor.build()).build();
    }

    private static void addProperty(TypeSpec.Builder type, MethodSpec.Builder constructor, TypeName propertyType,
            String name, String getter, String javadoc) {
        type.addField(propertyType, name, Modifier.PRIVATE, Modifier.FINAL);
        constructor.addParameter(propertyType, name).addStatement("this.$N = $N", name, name);
        MethodSpec.Builder method = MethodSpec.methodBuilder(getter)
                .addModifiers(Modifier.PUBLIC)
                .returns(propertyType)
                .addStatement("return $N", name);
        if (javadoc != null) {
            method.addJavadoc(javadoc);
        }
        type.addMethod(method.build());
    }

    /** JSON Schema also accepts integers written like 12.0. */
    private static Integer integer(JsonNode number) {
        return number == null ? null : number.decimalValue().intValueExact();
    }
}
