/*
 * Validates catalog/genres.json against its JSON Schema, then generates the Genre enum from it.
 * Run by the generate-genres execution of pom.xml, which provides project, log and properties.
 */
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import org.apache.maven.plugin.MojoFailureException
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

File catalog = new File(project.basedir, 'catalog/genres.json')
File schemaFile = new File(project.basedir, 'catalog/genres.schema.json')
File sourceRoot = new File(project.build.directory, 'generated-sources/genres')
String packageName = 'com.example.library.genre'

JsonNode parse(File file) {
    try {
        return JsonMapper.builder().build().readTree(file)
    } catch (JacksonException e) {
        throw new MojoFailureException("${file} is not valid JSON: ${e.message}".toString())
    }
}

/** Java string literal in pure ASCII, so that it depends on no source encoding. */
String literal(String value) {
    '"' + value.collect { String s ->
        char c = s.charAt(0)
        if (c == (char) '"' || c == (char) '\\') {
            return '\\' + s
        }
        // Octal for control characters: a Unicode escape would be an actual line break in the source
        c < 0x20 ? String.format('\\%03o', (int) c) : c < 0x7f ? s : String.format('\\u%04x', (int) c)
    }.join('') + '"'
}

/** 12.0 is an integer too for JSON Schema. */
int integer(JsonNode node) {
    node.decimalValue().intValueExact()
}

JsonNode genres = parse(catalog)
List<String> problems = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(parse(schemaFile))
        .validate(genres)
        .collect { "${it.instanceLocation}: ${it.message}".toString() }
if (!problems) {
    // The schema only forbids identical genres, but a code can name a single constant
    problems = genres.collect { it.get('code').stringValue() }.countBy { it }
            .findAll { it.value > 1 }
            .collect { "code ${it.key} is used by ${it.value} genres".toString() }
}
if (problems) {
    throw new MojoFailureException("${catalog} is not valid:\n  - ${problems.join('\n  - ')}".toString())
}

String constants = genres.collect { genre ->
    String minAge = genre.has('minAge') ? integer(genre.get('minAge')) : 'null'
    boolean restricted = genre.has('restricted') && genre.get('restricted').booleanValue()
    "    ${genre.get('code').stringValue()}(${literal(genre.get('label').stringValue())}, " +
            "${integer(genre.get('shelf'))}, ${restricted}, ${minAge})"
}.join(',\n')

String source = """\
package ${packageName};

/** Generated from catalog/genres.json: do not edit. */
public enum Genre {

${constants};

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

    /** Minimum age of the readers, or null if there is none. */
    public Integer getMinAge() {
        return minAge;
    }
}
"""

File target = new File(sourceRoot, packageName.replace('.', '/') + '/Genre.java')
target.parentFile.mkdirs()
// Left untouched when up to date, to avoid needless recompilations
if (!target.exists() || target.getText('UTF-8') != source) {
    target.setText(source, 'UTF-8')
}
project.addCompileSourceRoot(sourceRoot.path)
log.info("Generated Genre with ${genres.size()} genres")
