/*
 * Validates catalog/genres.json against catalog/genres.schema.json, then generates the Genre enum from it.
 * Run by the generate-genre execution in pom.xml, which provides the "project" and "log" variables.
 */
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

import javax.lang.model.SourceVersion

File catalog = new File(project.basedir, 'catalog')
File genresFile = new File(catalog, 'genres.json')
File schemaFile = new File(catalog, 'genres.schema.json')

void failBuild(File file, List<String> reasons) {
    String message = "${file} is not valid:\n" + reasons.collect { "  - $it" }.join('\n')
    log.error(message)
    throw new IllegalStateException(message)
}

JsonNode readJson(File file) {
    try {
        return new JsonMapper().readTree(file)
    } catch (JacksonException e) {
        failBuild(file, [e.message])
    }
}

/** Only ASCII in the result, so that it depends neither on the encoding nor on what the text contains. */
String javaString(String text) {
    StringBuilder literal = new StringBuilder('"')
    for (char c : text.toCharArray()) {
        int code = (int) c
        if (code == 0x22 || code == 0x5C) {          // quote, backslash
            literal.append('\\').append(c)
        } else if (code < 0x20) {                    // octal: \\u000a would be a real line break for javac
            literal.append(String.format('\\%03o', code))
        } else if (code < 0x7F) {
            literal.append(c)
        } else {
            literal.append(String.format('\\u%04x', code))
        }
    }
    return literal.append('"').toString()
}

// --- validate

JsonNode genres = readJson(genresFile)
def errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(readJson(schemaFile))
        .validate(genres)
if (errors) {
    failBuild(genresFile, errors.collect { "${it.instanceLocation}: ${it.message}".toString() })
}

// What the schema cannot express, but an enum needs
List<String> codes = genres.collect { it.get('code').asString() }
List<String> problems = codes.countBy { it }.findAll { it.value > 1 }.collect { "duplicate code ${it.key}".toString() }
problems += codes.findAll { !SourceVersion.isName(it) }.collect { "code ${javaString(it)} is not a Java name".toString() }
if (problems) {
    failBuild(genresFile, problems)
}

// --- generate

String constants = genres.collect { genre ->
    String label = javaString(genre.get('label').asString())
    int shelf = genre.get('shelf').decimalValue().intValueExact()
    boolean restricted = genre.has('restricted') && genre.get('restricted').booleanValue()
    String minAge = genre.has('minAge') ? genre.get('minAge').decimalValue().intValueExact() : 'null'
    "    ${genre.get('code').asString()}($label, $shelf, $restricted, $minAge)"
}.join(',\n')

File sourceRoot = new File(project.build.directory, 'generated-sources/genre')
File source = new File(sourceRoot, 'com/example/library/genre/Genre.java')
source.parentFile.mkdirs()
source.setText("""\
package com.example.library.genre;

/** Generated from catalog/genres.json by build-tools/GenerateGenre.groovy: do not edit. */
public enum Genre {

$constants;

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

    /** The minimum age of the borrower, or null if there is none. */
    public Integer getMinAge() {
        return minAge;
    }
}
""".toString(), 'UTF-8')
project.addCompileSourceRoot(sourceRoot.path)
log.info("Generated ${source} with ${codes.size()} genres")
