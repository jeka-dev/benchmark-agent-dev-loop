import com.fasterxml.jackson.databind.ObjectMapper
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion

def base = binding.hasVariable('project') ? project.basedir : projectDir
def out = binding.hasVariable('project') ? new File(project.build.directory, 'generated-sources/genres') : new File(outDir)
def json = new ObjectMapper().readTree(new File(base, 'catalog/genres.json'))
def schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
        .getSchema(new File(base, 'catalog/genres.schema.json').getText('UTF-8'))
def errors = schema.validate(json)
if (errors) throw new IllegalStateException('catalog/genres.json is not valid: ' + errors)
def text = new ObjectMapper()
def constants = json.collect { "    ${it.get('code').asText()}(${text.writeValueAsString(it.get('label').asText())}, ${it.get('shelf')}, ${it.get('minAge') ?: 'null'})" }
def file = new File(out, 'library/Genre.java')
file.parentFile.mkdirs()
file.setText("""package library;

public enum Genre {
${constants.join(',\n')};

    public final String label;
    public final int shelf;
    public final Integer minAge;

    Genre(String label, int shelf, Integer minAge) {
        this.label = label;
        this.shelf = shelf;
        this.minAge = minAge;
    }
}
""", 'UTF-8')
if (binding.hasVariable('project')) project.addCompileSourceRoot(out.path)
