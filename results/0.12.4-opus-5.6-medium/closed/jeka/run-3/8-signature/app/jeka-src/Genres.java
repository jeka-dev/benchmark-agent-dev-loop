import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import dev.jeka.core.api.file.JkPathFile;
import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDep;
import dev.jeka.core.tool.JkPostInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.core.tool.builtins.project.ProjectKBean;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Validates catalog/genres.json against its schema, and generates the Genre enum from it. */
@JkDep("com.networknt:json-schema-validator:3.0.9")
class Genres extends KBean {

    private static final String PACKAGE = "org.example.library";

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    @JkPostInit(required = true)
    private void postInit(ProjectKBean projectKBean) {
        projectKBean.project.compilation.addSourceGenerator("genres", this::generateEnum);
    }

    private void generateEnum(Path sourceDir) {
        Path catalog = getBaseDir().resolve("catalog");
        JsonNode genres = readJson(catalog.resolve("genres.json"));
        validate(genres, readJson(catalog.resolve("genres.schema.json")));

        JkPathFile.of(sourceDir.resolve(PACKAGE.replace('.', '/')).resolve("Genre.java")).write(enumSource(genres));
        JkLog.info("Genre enum generated with %s genres.", genres.size());
    }

    private static JsonNode readJson(Path file) {
        try {
            return JSON.readTree(JkPathFile.of(file).readAsString());
        } catch (JacksonException e) {
            throw new IllegalStateException(file + " is not valid JSON: " + e.getMessage(), e);
        }
    }

    private static void validate(JsonNode genres, JsonNode schemaNode) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schemaNode);
        List<Error> errors = schema.validate(genres);
        if (!errors.isEmpty()) {
            throw new IllegalStateException("catalog/genres.json does not match its schema:\n" + errors.stream()
                    .map(error -> "  - " + error.getInstanceLocation() + ": " + error.getMessage())
                    .collect(Collectors.joining("\n")));
        }
        // A JSON Schema can't tell that a property is unique among the items.
        Set<String> codes = new HashSet<>();
        for (JsonNode genre : genres) {
            String code = genre.get("code").asString();
            if (!codes.add(code)) {
                throw new IllegalStateException("catalog/genres.json has several genres with the code " + code);
            }
        }
    }

    private static String enumSource(JsonNode genres) {
        String constants = genres.valueStream()
                .map(genre -> "    %s(%s, %d, %b, %s)".formatted(
                        genre.get("code").asString(),
                        javaString(genre.get("label").asString()),
                        genre.get("shelf").asInt(),
                        genre.has("restricted") && genre.get("restricted").asBoolean(),
                        genre.has("minAge") ? genre.get("minAge").asInt() : "null"))
                .collect(Collectors.joining(",\n"));
        return """
                package %s;

                /** Generated from catalog/genres.json by jeka-src/Genres.java: do not edit. */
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

                    /** False when the catalog doesn't tell. */
                    public boolean isRestricted() {
                        return restricted;
                    }

                    /** Null when there is no minimum age. */
                    public Integer getMinAge() {
                        return minAge;
                    }
                }
                """.formatted(PACKAGE, constants);
    }

    /** A Java string literal, in ASCII so that it doesn't depend on the encoding of the compiler. */
    private static String javaString(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                literal.append("\\%03o".formatted((int) c)); // a unicode escape would be a real line break
            } else if (c > '~') {
                literal.append("\\u%04x".formatted((int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }
}
