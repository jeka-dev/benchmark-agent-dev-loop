package com.example.gradle;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.palantir.javapoet.CodeBlock;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validates the genres against their JSON Schema, then generates the {@code Genre} enum from them. */
@CacheableTask
public abstract class GenerateGenres extends DefaultTask {

    private static final TypeName STRING = TypeName.get(String.class);
    private static final TypeName NULLABLE_INT = TypeName.get(Integer.class);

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
        JsonNode genres = parse(getGenres().get().getAsFile());
        validate(genres);

        getFileSystem().delete(spec -> spec.delete(getOutputDirectory()));
        JavaFile.builder(getPackageName().get(), genreEnum(genres))
                .indent("    ")
                .skipJavaLangImports(true)
                .build()
                .writeTo(getOutputDirectory().get().getAsFile().toPath());
    }

    private static JsonNode parse(File file) {
        try {
            return JsonMapper.shared().readTree(file);
        } catch (JacksonException e) {
            throw new GradleException(file + " is not well-formed JSON: " + e.getMessage(), e);
        }
    }

    private void validate(JsonNode genres) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(parse(getSchema().get().getAsFile()));
        List<Error> errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            throw invalid(errors.stream()
                    .map(error -> error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining("\n  - ")));
        }

        // JSON Schema can only require whole items to be unique, not one of their properties.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                throw invalid("several genres have the code " + code);
            }
        }
    }

    private GradleException invalid(String reasons) {
        return new GradleException(getGenres().get().getAsFile() + " is not valid:\n  - " + reasons);
    }

    private TypeSpec genreEnum(JsonNode genres) {
        TypeSpec.Builder type = TypeSpec.enumBuilder("Genre")
                .addModifiers(Modifier.PUBLIC)
                .addJavadoc("A genre of the library. Generated from $L: do not edit.\n",
                        getGenres().get().getAsFile().getName());
        for (JsonNode genre : genres) {
            JsonNode restricted = genre.get("restricted");
            JsonNode minAge = genre.get("minAge");
            CodeBlock values = CodeBlock.of("$S, $L, $L, $L",
                    genre.get("label").asString(),
                    genre.get("shelf").asInt(),
                    restricted != null && restricted.asBoolean(),
                    minAge == null ? "null" : minAge.asInt());
            type.addEnumConstant(genre.get("code").asString(), TypeSpec.anonymousClassBuilder(values).build());
        }

        MethodSpec.Builder constructor = MethodSpec.constructorBuilder();
        addProperty(type, constructor, STRING, "label", "getLabel", null);
        addProperty(type, constructor, TypeName.INT, "shelf", "getShelf", null);
        addProperty(type, constructor, TypeName.BOOLEAN, "restricted", "isRestricted", null);
        addProperty(type, constructor, NULLABLE_INT, "minAge", "getMinAge",
                "Returns the minimum age, or null if there is none.\n");
        return type.addMethod(constructor.build()).build();
    }

    private static void addProperty(TypeSpec.Builder type, MethodSpec.Builder constructor,
            TypeName propertyType, String name, String getterName, String getterJavadoc) {
        type.addField(propertyType, name, Modifier.PRIVATE, Modifier.FINAL);
        constructor.addParameter(propertyType, name).addStatement("this.$N = $N", name, name);
        MethodSpec.Builder getter = MethodSpec.methodBuilder(getterName)
                .addModifiers(Modifier.PUBLIC)
                .returns(propertyType)
                .addStatement("return $N", name);
        if (getterJavadoc != null) {
            getter.addJavadoc(getterJavadoc);
        }
        type.addMethod(getter.build());
    }
}
