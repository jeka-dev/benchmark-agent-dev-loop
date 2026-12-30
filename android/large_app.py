"""Generates an Android application of the size of a real one: 400 Kotlin files, in one module, with Compose.

99 features of four files (model, repository, state, screen), which use each other and a common file, and 33 unit tests. The code is
generated, so more regular than a real one, but every file is compiled, reachable from the first screen, and used by others.
"""
import shutil
from pathlib import Path

HERE = Path(__file__).parent
FEATURES = 99
PACKAGE = "com.example.large"

MODEL = '''package {pkg}.f{n}

import {pkg}.common.Labelled
import {pkg}.common.Money
{imports}
enum class Status{n}(override val label: String) : Labelled {{ OPEN("Open"), PAID("Paid"), LATE("Late"), CLOSED("Closed") }}

data class Item{n}(
    val id: Long,
    val title: String,
    val price: Money,
    val status: Status{n} = Status{n}.OPEN,
    val tags: Set<String> = emptySet(),{field}
) {{
    val isDone get() = status == Status{n}.PAID || status == Status{n}.CLOSED
    fun matches(query: String) = query.isBlank() || title.contains(query.trim(), ignoreCase = true) || query in tags
}}

sealed interface Event{n} {{
    data class Added(val item: Item{n}) : Event{n}
    data class Removed(val id: Long) : Event{n}
    data class Searched(val query: String) : Event{n}
    data object Cleared : Event{n}
}}
'''

REPOSITORY = '''package {pkg}.f{n}

import {pkg}.common.Money
import {pkg}.common.sumMoney
{imports}
interface Repository{n} {{
    fun all(): List<Item{n}>
    fun add(item: Item{n}): Boolean
    fun remove(id: Long): Boolean
    fun search(query: String): List<Item{n}>
    fun totals(): Map<Status{n}, Money>
}}

class MemoryRepository{n}({parameter}) : Repository{n} {{
    private val items = sortedMapOf<Long, Item{n}>()

    override fun all() = items.values.toList()

    override fun add(item: Item{n}): Boolean {{
        if (item.title.isBlank() || item.id in items) return false
        items[item.id] = item.copy(title = item.title.trim())
        return true
    }}

    override fun remove(id: Long) = items.remove(id) != null

    override fun search(query: String) = items.values
        .filter {{ it.matches(query) }}
        .sortedWith(compareBy({{ it.isDone }}, {{ it.title.lowercase() }}))

    override fun totals() = items.values.groupBy {{ it.status }}.mapValues {{ (_, group) -> group.map {{ it.price }}.sumMoney() }}

    fun size() = items.size + {offset}
{extra}}}
'''

STATE = '''package {pkg}.f{n}

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import {pkg}.common.Money

class State{n}(private val repository: Repository{n}) {{
    var query by mutableStateOf("")
        private set
    var items by mutableStateOf(repository.all())
        private set
    private var next = 1L

    val summary: String
        get() {{
            val done = items.count {{ it.isDone }}
            return "${{items.size}} items, $done done, ${{repository.totals().size}} groups"
        }}

    fun handle(event: Event{n}) {{
        when (event) {{
            is Event{n}.Added -> repository.add(event.item)
            is Event{n}.Removed -> repository.remove(event.id)
            is Event{n}.Searched -> query = event.query
            Event{n}.Cleared -> query = ""
        }}
        items = repository.search(query)
    }}

    fun create(title: String, cents: Long) = handle(Event{n}.Added(Item{n}(next++, title, Money(cents), tags = setOf("t{n}"))))
}}
'''

SCREEN = '''package {pkg}.f{n}

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import {pkg}.common.Header

@Composable
fun Screen{n}(state: State{n} = remember {{ State{n}(MemoryRepository{n}({argument})) }}, onBack: () -> Unit = {{}}) {{
    Column(Modifier.padding(16.dp)) {{
        Header("Feature {n}", onBack)
        TextField(state.query, {{ state.handle(Event{n}.Searched(it)) }}, Modifier.fillMaxWidth(), label = {{ Text("Search") }})
        Button({{ state.create("Item ${{state.items.size + 1}}", 1250) }}) {{ Text("Add") }}
        Text(state.summary, style = MaterialTheme.typography.bodySmall)
        LazyColumn {{ items(state.items) {{ Row{n}(it) {{ state.handle(Event{n}.Removed(it.id)) }} }} }}
    }}
}}

@Composable
private fun Row{n}(item: Item{n}, onRemove: () -> Unit) {{
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {{
        Text(item.title, Modifier.weight(1f))
        Text(item.price.format())
        Text(item.status.label, Modifier.padding(horizontal = 8.dp))
        TextButton(onRemove) {{ Text("Remove") }}
    }}
}}
'''

TEST = '''package {pkg}.f{n}

import {pkg}.common.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class Repository{n}Test {{
    private val repository = MemoryRepository{n}({argument})

    @Test
    fun addsAndSearches() {{
        repository.add(Item{n}(1, " One ", Money(100)))
        assertFalse(repository.add(Item{n}(1, "Again", Money(100))))
        assertEquals(listOf("One"), repository.search("on").map {{ it.title }})
    }}

    @Test
    fun totals() {{
        repository.add(Item{n}(1, "One", Money(100)))
        repository.add(Item{n}(2, "Two", Money(250)))
        assertEquals(mapOf(Status{n}.OPEN to Money(350)), repository.totals())
    }}
}}
'''

COMMON = {
    "Money.kt": '''package {pkg}.common

data class Money(val cents: Long) {{
    operator fun plus(other: Money) = Money(cents + other.cents)
    fun format() = "%d.%02d".format(cents / 100, cents % 100)
}}

fun Iterable<Money>.sumMoney() = fold(Money(0)) {{ total, money -> total + money }}
''',
    "Labelled.kt": '''package {pkg}.common

interface Labelled {{
    val label: String
}}
''',
    "Header.kt": '''package {pkg}.common

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun Header(title: String, onBack: () -> Unit) {{
    Row {{
        TextButton(onBack) {{ Text("Back") }}
        Text(title, style = MaterialTheme.typography.titleLarge)
    }}
}}
''',
}


def generate(target, tool):
    """Writes the application, with the build files of the tool: those of the bookmarks application, whose dependencies are the same."""
    target = Path(target)
    source = target / "src/main/kotlin/com/example/large"
    reference = HERE / "reference-bookmarks"
    shutil.copytree(reference / "app/src/main/res", target / "src/main/res")
    manifest = (reference / "app/src/main/AndroidManifest.xml").read_text()
    _write(target / "src/main/AndroidManifest.xml", manifest.replace("bookmarks", "large"))
    for f in (reference / tool).iterdir():
        if f.name != "build.sh":
            _write(target / f.name, f.read_text().replace("com.example:bookmarks", "com.example:large")
                   .replace("com.example.bookmarks", PACKAGE).replace('"bookmarks"', '"large"'))
    if tool == "gradle":
        with open(target / "gradle.properties", "a") as f:
            f.write("org.gradle.configuration-cache=true\norg.gradle.caching=true\norg.gradle.parallel=true\n")
    for name, text in COMMON.items():
        _write(source / "common" / name, text.format(pkg=PACKAGE))
    for i in range(1, FEATURES + 1):
        n, before = f"{i:02}", f"{i - 1:02}"
        first = i == 1
        values = {
            "pkg": PACKAGE, "n": n, "offset": i,
            "imports": "" if first else f"import {PACKAGE}.f{before}.Item{before}\n",
            "field": "" if first else f"\n    val origin: Item{before}? = null,",
            "parameter": "" if first else f"private val origins: List<Item{before}> = emptyList()",
            "argument": "",
            "extra": "" if first else f"\n    fun origin(query: String) = origins.firstOrNull {{ it.matches(query) }}\n",
        }
        for name, text in (("Item", MODEL), ("Repository", REPOSITORY), ("State", STATE), ("Screen", SCREEN)):
            _write(source / f"f{n}" / f"{name}{n}.kt", text.format(**values))
        if i % 3 == 0:
            _write(target / f"src/test/kotlin/com/example/large/f{n}/Repository{n}Test.kt", TEST.format(**values))
    numbers = [f"{i:02}" for i in range(1, FEATURES + 1)]
    _write(source / "MainActivity.kt", "\n".join([
        f"package {PACKAGE}", "", "import android.os.Bundle", "import androidx.activity.ComponentActivity",
        "import androidx.activity.compose.setContent", "import androidx.compose.foundation.lazy.LazyColumn",
        "import androidx.compose.foundation.lazy.items", "import androidx.compose.material3.MaterialTheme",
        "import androidx.compose.material3.Text", "import androidx.compose.material3.TextButton",
        "import androidx.compose.runtime.Composable", "import androidx.compose.runtime.getValue",
        "import androidx.compose.runtime.mutableStateOf", "import androidx.compose.runtime.remember", "import androidx.compose.runtime.setValue",
        *[f"import {PACKAGE}.f{n}.Screen{n}" for n in numbers], "",
        "class MainActivity : ComponentActivity() {", "    override fun onCreate(savedInstanceState: Bundle?) {",
        "        super.onCreate(savedInstanceState)", "        setContent { MaterialTheme { App() } }", "    }", "}", "",
        "@Composable", "private fun App() {", "    var current by remember { mutableStateOf(0) }", "    val back = { current = 0 }",
        "    when (current) {", *[f"        {int(n)} -> Screen{n}(onBack = back)" for n in numbers],
        f"        else -> LazyColumn {{ items((1..{FEATURES}).toList()) {{ TextButton({{ current = it }}) {{ Text(\"Feature $it\") }} }} }}",
        "    }", "}", ""]))


def _write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)
