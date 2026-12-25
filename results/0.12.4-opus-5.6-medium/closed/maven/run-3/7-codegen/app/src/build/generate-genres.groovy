// Run by the build (see pom.xml): validates catalog/genres.json against its JSON Schema, then
// generates the Genre enum from it. The build provides `project` and `log`, and the properties below.
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import org.apache.maven.plugin.MojoFailureException
import tools.jackson.core.JacksonException
import tools.jackson.core.StreamReadFeature
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

File genresFile = new File(project.basedir, 'catalog/genres.json')
File schemaFile = new File(project.basedir, 'catalog/genres.schema.json')
File sourceRoot = new File(project.build.directory, 'generated-sources/genres')
String packageName = 'com.example.library'

def failBuild = { File file, List<String> reasons ->
    reasons.each { log.error("${file.name}: ${it}".toString()) }
    throw new MojoFailureException("${file} is not valid: ${reasons.join('; ')}".toString())
}

JsonMapper mapper = JsonMapper.builder()
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .build()
def readJson = { File file ->
    try {
        return mapper.readTree(file.getText('UTF-8')) // as text, to get line numbers in errors
    } catch (JacksonException e) {
        failBuild(file, ["line ${e.location.lineNr}, column ${e.location.columnNr}: ${e.originalMessage}".toString()])
    }
}

// --- Validation
JsonNode genres = readJson(genresFile)
def schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(readJson(schemaFile))
List<String> errors = schema.validate(genres).collect { "${it.instanceLocation}: ${it.message}".toString() }
if (errors) {
    failBuild(genresFile, errors)
}
// The schema cannot express that codes are unique, which the constants of an enum must be.
List<String> codes = genres.collect { it.get('code').stringValue() }
List<String> duplicates = codes.countBy { it }.findAll { it.value > 1 }.keySet().toList()
if (duplicates) {
    failBuild(genresFile, duplicates.collect { "code ${it} is used by several genres".toString() })
}

// --- Generation
def javaString = { String value ->
    def escaped = value.collectReplacements { char c ->
        if (c == ('"' as char) || c == ('\\' as char)) {
            return '\\' + c
        }
        // Octal for control characters: a unicode escape would be a real line break in the source.
        c < 0x20 ? String.format('\\%03o', (int) c) : c > 0x7e ? String.format('\\u%04x', (int) c) : null
    }
    '"' + escaped + '"'
}
String constants = genres.collect { genre ->
    // A schema integer may be written 12.0, hence the conversion.
    def integer = { String name -> genre.has(name) ? genre.get(name).decimalValue().intValueExact() : null }
    boolean restricted = genre.has('restricted') && genre.get('restricted').booleanValue()
    "    ${genre.get('code').stringValue()}(${javaString(genre.get('label').stringValue())}, " +
            "${integer('shelf')}, ${restricted}, ${integer('minAge')})"
}.join(',\n')

String source = """\
package ${packageName};

/** Genres of the library. Generated from catalog/genres.json by the build: do not edit. */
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

    /** Minimum age of the borrower, or null if there is none. */
    public Integer getMinAge() {
        return minAge;
    }
}
"""
File target = new File(sourceRoot, "${packageName.replace('.', '/')}/Genre.java")
// Left untouched when up to date, so that the application is not recompiled for nothing.
if (!target.exists() || target.getText('UTF-8') != source) {
    target.parentFile.mkdirs()
    target.setText(source, 'UTF-8')
}
project.addCompileSourceRoot(sourceRoot.path)
log.info("Genre enum generated with ${codes.size()} genres".toString())
