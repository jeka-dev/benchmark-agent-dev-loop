package com.example.build;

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
import javax.inject.Inject;
import javax.lang.model.element.Modifier;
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

/** Validates the genres against their JSON Schema, then generates the {@code Genre} enum from them. */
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
        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));

        File file = getGenres().get().getAsFile();
        JsonNode genres = read(file);
        validate(file, genres);
        JavaFile.builder(getPackageName().get(), genreEnum(genres))
                .addFileComment("Generated from $L by the $L task. Do not edit.", file.getName(), getName())
                .skipJavaLangImports(true)
                .indent("    ")
                .build()
                .writeTo(getOutputDirectory().get().getAsFile().toPath());
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (JacksonException e) {
            throw new GradleException("Cannot read %s: %s".formatted(file, e.getMessage()), e);
        }
    }

    private void validate(File file, JsonNode genres) {
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read(getSchema().get().getAsFile()))
                .validate(genres);
        if (!errors.isEmpty()) {
            throw new GradleException("%s does not match its schema:%n%s".formatted(file, errors.stream()
                    .map(error -> "  - " + error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining(System.lineSeparator()))));
        }
        // The schema cannot express this, but two constants of an enum cannot have the same name.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                throw new GradleException("%s has several genres with the code %s".formatted(file, code));
            }
        }
    }

    private static TypeSpec genreEnum(JsonNode genres) {
        TypeSpec.Builder type = TypeSpec.enumBuilder("Genre").addModifiers(Modifier.PUBLIC);
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            type.addEnumConstant(genre.get("code").asString(), TypeSpec.anonymousClassBuilder(
                    "$S, $L, $L, $L",
                    genre.get("label").asString(),
                    genre.get("shelf").intValue(),
                    restricted != null && restricted.booleanValue(),
                    minAge == null ? null : minAge.intValue()).build());
        }

        MethodSpec.Builder constructor = MethodSpec.constructorBuilder();
        addProperty(type, constructor, TypeName.get(String.class), "label", "getLabel", null);
        addProperty(type, constructor, TypeName.INT, "shelf", "getShelf", null);
        addProperty(type, constructor, TypeName.BOOLEAN, "restricted", "isRestricted", null);
        addProperty(type, constructor, TypeName.get(Integer.class), "minAge", "getMinAge",
                "Returns the minimum age, or null if there is none.");
        return type.addMethod(constructor.build()).build();
    }

    private static void addProperty(
            TypeSpec.Builder type, MethodSpec.Builder constructor,
            TypeName propertyType, String name, String getter, String javadoc) {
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
}
