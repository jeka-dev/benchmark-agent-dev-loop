"""Generates the same Android application twice, in Kotlin and in Java: 400 source files, with XML layouts, as Java has no Compose.

Both have the same packages, files, classes and members, one for one: 99 features of four files (model, repository, state, screen) and
a layout, three common files, the activity, and 33 test classes. Each language is written its usual way: a Kotlin property is a private
field with its accessors in Java.
"""
import shutil
from pathlib import Path

HERE = Path(__file__).parent
FEATURES = 99
PACKAGE = "com.example.large"

KOTLIN = {
    "common/Money": '''package com.example.large.common

data class Money(val cents: Long) {
    operator fun plus(other: Money) = Money(cents + other.cents)

    fun format() = "%d.%02d".format(cents / 100, cents % 100)

    companion object {
        @JvmStatic
        fun sum(all: Iterable<Money>) = all.fold(Money(0)) { total, money -> total + money }
    }
}
''',
    "common/Labelled": '''package com.example.large.common

interface Labelled {
    val label: String
}
''',
    "common/Header": '''package com.example.large.common

import android.view.View
import android.widget.TextView
import com.example.large.R

object Header {
    fun show(root: View, title: String, onBack: Runnable) {
        root.findViewById<TextView>(R.id.title).text = title
        root.findViewById<View>(R.id.back).setOnClickListener { onBack.run() }
    }
}
''',
    "Item": '''package com.example.large.f@N@

import com.example.large.common.Labelled
import com.example.large.common.Money
#import com.example.large.f@P@.Item@P@

data class Item@N@(
    val id: Long,
    val title: String,
    val price: Money,
    val status: Status = Status.OPEN,
    val tags: Set<String> = emptySet(),
#    val origin: Item@P@? = null,
) {
    enum class Status(override val label: String) : Labelled { OPEN("Open"), PAID("Paid"), LATE("Late"), CLOSED("Closed") }

    val isDone get() = status == Status.PAID || status == Status.CLOSED

    fun matches(query: String) = query.isBlank() || title.contains(query.trim(), ignoreCase = true) || query in tags
}
''',
    "Repository": '''package com.example.large.f@N@

import com.example.large.common.Money
#import com.example.large.f@P@.Item@P@
import java.util.TreeMap

interface Repository@N@ {
    fun all(): List<Item@N@>
    fun add(item: Item@N@): Boolean
    fun remove(id: Long): Boolean
    fun search(query: String): List<Item@N@>
    fun totals(): Map<Item@N@.Status, Money>

    class Memory : Repository@N@ {
        private val items = TreeMap<Long, Item@N@>()

        override fun all() = items.values.toList()

        override fun add(item: Item@N@): Boolean {
            if (item.title.isBlank() || item.id in items) return false
            items[item.id] = item.copy(title = item.title.trim())
            return true
        }

        override fun remove(id: Long) = items.remove(id) != null

        override fun search(query: String) = items.values
            .filter { it.matches(query) }
            .sortedWith(compareBy({ it.isDone }, { it.title.lowercase() }))

        override fun totals() = items.values.groupBy { it.status }.mapValues { (_, group) -> Money.sum(group.map { it.price }) }
#
#        fun origins(): List<Item@P@> = items.values.mapNotNull { it.origin }

        fun size() = items.size + 1
    }
}
''',
    "State": '''package com.example.large.f@N@

import com.example.large.common.Money

class State@N@(private val repository: Repository@N@) {
    var query = ""
        private set
    var items = repository.all()
        private set
    var onChange = Runnable { }
    private var next = 1L

    val summary: String
        get() {
            val done = items.count { it.isDone }
            return "${items.size} items, $done done, ${repository.totals().size} groups"
        }

    fun create(title: String, cents: Long) {
        repository.add(Item@N@(next++, title, Money(cents), tags = setOf("t@N@")))
        refresh()
    }

    fun remove(item: Item@N@) {
        repository.remove(item.id)
        refresh()
    }

    fun search(text: String) {
        query = text
        refresh()
    }

    private fun refresh() {
        items = repository.search(query)
        onChange.run()
    }
}
''',
    "Screen": '''package com.example.large.f@N@

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import com.example.large.R
import com.example.large.common.Header

class Screen@N@(context: Context, onBack: Runnable) : FrameLayout(context) {
    private val state = State@N@(Repository@N@.Memory())
    private val rows = Rows()

    init {
        LayoutInflater.from(context).inflate(R.layout.screen_@N@, this)
        Header.show(this, "Feature @N@", onBack)
        findViewById<ListView>(R.id.items).adapter = rows
        findViewById<View>(R.id.add).setOnClickListener { state.create("Item ${state.items.size + 1}", 1250) }
        findViewById<EditText>(R.id.search).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(text: Editable) = state.search(text.toString())
        })
        state.onChange = Runnable { show() }
        show()
    }

    private fun show() {
        findViewById<TextView>(R.id.summary).text = state.summary
        rows.notifyDataSetChanged()
    }

    private inner class Rows : BaseAdapter() {
        override fun getCount() = state.items.size
        override fun getItem(position: Int) = state.items[position]
        override fun getItemId(position: Int) = state.items[position].id

        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val view = recycled ?: LayoutInflater.from(context).inflate(R.layout.row, parent, false)
            val item = state.items[position]
            view.findViewById<TextView>(R.id.name).text = item.title
            view.findViewById<TextView>(R.id.price).text = item.price.format()
            view.findViewById<TextView>(R.id.status).text = item.status.label
            view.findViewById<View>(R.id.remove).setOnClickListener { state.remove(item) }
            return view
        }
    }
}
''',
    "Test": '''package com.example.large.f@N@

import com.example.large.common.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class Repository@N@Test {
    private val repository = Repository@N@.Memory()

    @Test
    fun addsAndSearches() {
        repository.add(Item@N@(1, " One ", Money(100)))
        assertFalse(repository.add(Item@N@(1, "Again", Money(100))))
        assertEquals(listOf("One"), repository.search("on").map { it.title })
    }

    @Test
    fun totals() {
        repository.add(Item@N@(1, "One", Money(100)))
        repository.add(Item@N@(2, "Two", Money(250)))
        assertEquals(mapOf(Item@N@.Status.OPEN to Money(350)), repository.totals())
    }
}
''',
    "MainActivity": '''package com.example.large

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.appcompat.app.AppCompatActivity
@IMPORTS@

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showFeatures()
    }

    private fun showFeatures() {
        val list = ListView(this)
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, (1..@COUNT@).map { "Feature $it" })
        list.setOnItemClickListener { _, _, position, _ -> setContentView(screen(position + 1)) }
        setContentView(list)
    }

    private fun screen(number: Int): View {
        val back = Runnable { showFeatures() }
        return when (number) {
@CASES@
            else -> throw IllegalArgumentException("No feature $number")
        }
    }
}
''',
}

JAVA = {
    "common/Money": '''package com.example.large.common;

import java.util.Locale;
import java.util.Objects;

public final class Money {
    private final long cents;

    public Money(long cents) {
        this.cents = cents;
    }

    public long getCents() {
        return cents;
    }

    public Money plus(Money other) {
        return new Money(cents + other.cents);
    }

    public String format() {
        return String.format(Locale.getDefault(), "%d.%02d", cents / 100, cents % 100);
    }

    public static Money sum(Iterable<Money> all) {
        Money total = new Money(0);
        for (Money money : all) {
            total = total.plus(money);
        }
        return total;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Money && ((Money) other).cents == cents;
    }

    @Override
    public int hashCode() {
        return Objects.hash(cents);
    }

    @Override
    public String toString() {
        return "Money(cents=" + cents + ")";
    }
}
''',
    "common/Labelled": '''package com.example.large.common;

public interface Labelled {
    String getLabel();
}
''',
    "common/Header": '''package com.example.large.common;

import android.view.View;
import android.widget.TextView;
import com.example.large.R;

public final class Header {
    private Header() {
    }

    public static void show(View root, String title, Runnable onBack) {
        root.<TextView>findViewById(R.id.title).setText(title);
        root.findViewById(R.id.back).setOnClickListener(view -> onBack.run());
    }
}
''',
    "Item": '''package com.example.large.f@N@;

import com.example.large.common.Labelled;
import com.example.large.common.Money;
#import com.example.large.f@P@.Item@P@;
import java.util.Collections;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class Item@N@ {
    public enum Status implements Labelled {
        OPEN("Open"), PAID("Paid"), LATE("Late"), CLOSED("Closed");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        @Override
        public String getLabel() {
            return label;
        }
    }

    private final long id;
    private final String title;
    private final Money price;
    private final Status status;
    private final Set<String> tags;
#    private Item@P@ origin;

    public Item@N@(long id, String title, Money price) {
        this(id, title, price, Status.OPEN, Collections.emptySet());
    }

    public Item@N@(long id, String title, Money price, Status status, Set<String> tags) {
        this.id = id;
        this.title = title;
        this.price = price;
        this.status = status;
        this.tags = tags;
    }

    public Item@N@ withTitle(String newTitle) {
        return new Item@N@(id, newTitle, price, status, tags);
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public Money getPrice() {
        return price;
    }

    public Status getStatus() {
        return status;
    }

    public Set<String> getTags() {
        return tags;
    }
#
#    public Item@P@ getOrigin() {
#        return origin;
#    }

    public boolean isDone() {
        return status == Status.PAID || status == Status.CLOSED;
    }

    public boolean matches(String query) {
        String text = query.trim().toLowerCase(Locale.ROOT);
        return text.isEmpty() || title.toLowerCase(Locale.ROOT).contains(text) || tags.contains(query);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Item@N@)) {
            return false;
        }
        Item@N@ item = (Item@N@) other;
        return item.id == id && item.title.equals(title) && item.price.equals(price) && item.status == status && item.tags.equals(tags);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, price, status, tags);
    }

    @Override
    public String toString() {
        return "Item@N@(id=" + id + ", title=" + title + ", price=" + price + ", status=" + status + ", tags=" + tags + ")";
    }
}
''',
    "Repository": '''package com.example.large.f@N@;

import com.example.large.common.Money;
#import com.example.large.f@P@.Item@P@;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

public interface Repository@N@ {
    List<Item@N@> all();
    boolean add(Item@N@ item);
    boolean remove(long id);
    List<Item@N@> search(String query);
    Map<Item@N@.Status, Money> totals();

    class Memory implements Repository@N@ {
        private final Map<Long, Item@N@> items = new TreeMap<>();

        @Override
        public List<Item@N@> all() {
            return new ArrayList<>(items.values());
        }

        @Override
        public boolean add(Item@N@ item) {
            if (item.getTitle().trim().isEmpty() || items.containsKey(item.getId())) {
                return false;
            }
            items.put(item.getId(), item.withTitle(item.getTitle().trim()));
            return true;
        }

        @Override
        public boolean remove(long id) {
            return items.remove(id) != null;
        }

        @Override
        public List<Item@N@> search(String query) {
            return items.values().stream()
                    .filter(item -> item.matches(query))
                    .sorted(Comparator.comparing(Item@N@::isDone).thenComparing(item -> item.getTitle().toLowerCase(Locale.ROOT)))
                    .collect(Collectors.toList());
        }

        @Override
        public Map<Item@N@.Status, Money> totals() {
            Map<Item@N@.Status, Money> result = new EnumMap<>(Item@N@.Status.class);
            items.values().forEach(item -> result.merge(item.getStatus(), item.getPrice(), Money::plus));
            return result;
        }
#
#        public List<Item@P@> origins() {
#            return items.values().stream().map(Item@N@::getOrigin).filter(Objects::nonNull).collect(Collectors.toList());
#        }

        public int size() {
            return items.size() + 1;
        }
    }
}
''',
    "State": '''package com.example.large.f@N@;

import com.example.large.common.Money;
import java.util.Collections;
import java.util.List;

public class State@N@ {
    private final Repository@N@ repository;
    private String query = "";
    private List<Item@N@> items;
    private Runnable onChange = () -> { };
    private long next = 1;

    public State@N@(Repository@N@ repository) {
        this.repository = repository;
        this.items = repository.all();
    }

    public String getQuery() {
        return query;
    }

    public List<Item@N@> getItems() {
        return items;
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public String getSummary() {
        long done = items.stream().filter(Item@N@::isDone).count();
        return items.size() + " items, " + done + " done, " + repository.totals().size() + " groups";
    }

    public void create(String title, long cents) {
        repository.add(new Item@N@(next++, title, new Money(cents), Item@N@.Status.OPEN, Collections.singleton("t@N@")));
        refresh();
    }

    public void remove(Item@N@ item) {
        repository.remove(item.getId());
        refresh();
    }

    public void search(String text) {
        query = text;
        refresh();
    }

    private void refresh() {
        items = repository.search(query);
        onChange.run();
    }
}
''',
    "Screen": '''package com.example.large.f@N@;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;
import com.example.large.R;
import com.example.large.common.Header;

public class Screen@N@ extends FrameLayout {
    private final State@N@ state = new State@N@(new Repository@N@.Memory());
    private final Rows rows = new Rows();

    public Screen@N@(Context context, Runnable onBack) {
        super(context);
        LayoutInflater.from(context).inflate(R.layout.screen_@N@, this);
        Header.show(this, "Feature @N@", onBack);
        this.<ListView>findViewById(R.id.items).setAdapter(rows);
        findViewById(R.id.add).setOnClickListener(view -> state.create("Item " + (state.getItems().size() + 1), 1250));
        this.<EditText>findViewById(R.id.search).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                state.search(text.toString());
            }
        });
        state.setOnChange(this::show);
        show();
    }

    private void show() {
        this.<TextView>findViewById(R.id.summary).setText(state.getSummary());
        rows.notifyDataSetChanged();
    }

    private class Rows extends BaseAdapter {
        @Override
        public int getCount() {
            return state.getItems().size();
        }

        @Override
        public Item@N@ getItem(int position) {
            return state.getItems().get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).getId();
        }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            View view = recycled != null ? recycled : LayoutInflater.from(getContext()).inflate(R.layout.row, parent, false);
            Item@N@ item = getItem(position);
            view.<TextView>findViewById(R.id.name).setText(item.getTitle());
            view.<TextView>findViewById(R.id.price).setText(item.getPrice().format());
            view.<TextView>findViewById(R.id.status).setText(item.getStatus().getLabel());
            view.findViewById(R.id.remove).setOnClickListener(button -> state.remove(item));
            return view;
        }
    }
}
''',
    "Test": '''package com.example.large.f@N@;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.example.large.common.Money;
import java.util.Collections;
import org.junit.Test;

public class Repository@N@Test {
    private final Repository@N@ repository = new Repository@N@.Memory();

    @Test
    public void addsAndSearches() {
        repository.add(new Item@N@(1, " One ", new Money(100)));
        assertFalse(repository.add(new Item@N@(1, "Again", new Money(100))));
        assertEquals(1, repository.search("on").size());
        assertEquals("One", repository.search("on").get(0).getTitle());
    }

    @Test
    public void totals() {
        repository.add(new Item@N@(1, "One", new Money(100)));
        repository.add(new Item@N@(2, "Two", new Money(250)));
        assertEquals(Collections.singletonMap(Item@N@.Status.OPEN, new Money(350)), repository.totals());
    }
}
''',
    "MainActivity": '''package com.example.large;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import androidx.appcompat.app.AppCompatActivity;
@IMPORTS@
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showFeatures();
    }

    private void showFeatures() {
        List<String> names = new ArrayList<>();
        for (int i = 1; i <= @COUNT@; i++) {
            names.add("Feature " + i);
        }
        ListView list = new ListView(this);
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
        list.setOnItemClickListener((parent, view, position, id) -> setContentView(screen(position + 1)));
        setContentView(list);
    }

    private View screen(int number) {
        Runnable back = this::showFeatures;
        switch (number) {
@CASES@
            default: throw new IllegalArgumentException("No feature " + number);
        }
    }
}
''',
}

LAYOUT = '''<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="vertical" android:padding="16dp">
    <TextView android:id="@+id/title" android:layout_width="match_parent" android:layout_height="wrap_content" android:textSize="22sp" />
    <Button android:id="@+id/back" android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="@string/back" />
    <EditText android:id="@+id/search" android:layout_width="match_parent" android:layout_height="wrap_content"
        android:hint="@string/search_@N@" android:inputType="text" />
    <Button android:id="@+id/add" android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="@string/add" />
    <TextView android:id="@+id/summary" android:layout_width="match_parent" android:layout_height="wrap_content" />
    <ListView android:id="@+id/items" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" />
</LinearLayout>
'''

ROW = '''<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
    <TextView android:id="@+id/name" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" />
    <TextView android:id="@+id/price" android:layout_width="wrap_content" android:layout_height="wrap_content" />
    <TextView android:id="@+id/status" android:layout_width="wrap_content" android:layout_height="wrap_content" android:padding="8dp" />
    <Button android:id="@+id/remove" android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="@string/remove" />
</LinearLayout>
'''

MANIFEST = '''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:label="@string/app_name" android:theme="@style/Theme.AppCompat.Light">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
'''

GRADLE = '''@KOTLIN@plugins {
    id("com.android.application") version "9.5.3"
}
android {
    namespace = "com.example.large"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.large"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    testImplementation("junit:junit:4.13.2")
}
'''

GRADLE_KOTLIN = '''buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0") }
}
'''

JEKA = '''jeka.version=0.12.5
jeka.java.version=21
jeka.classpath=dev.jeka:android-plugin:0.12.5-0@CLASSPATH@
@project=on
@project.moduleId=com.example:large
@project.version=1.0.0
@project.javaVersion=21
@android=on
@android.type=APP
@android.namespace=com.example.large
@android.compileSdk=36
@android.minSdk=26
@android.acceptLicense=true
'''

JEKA_DEPS = '''[compile]
androidx.appcompat:appcompat:1.7.1

[test]
junit:junit:4.13.2
org.junit.vintage:junit-vintage-engine:5.13.4
'''


def generate(target, tool, language):
    """Writes the application in 'kotlin' or in 'java', with the build files of the tool."""
    target, kotlin = Path(target), language == "kotlin"
    templates, extension = (KOTLIN, "kt") if kotlin else (JAVA, "java")
    source, test = target / f"src/main/{language}/com/example/large", target / f"src/test/{language}/com/example/large"
    res = target / "src/main/res"
    numbers = [f"{i:02}" for i in range(1, FEATURES + 1)]
    _write(target / "src/main/AndroidManifest.xml", MANIFEST)
    _write(res / "layout/row.xml", ROW)
    strings = {"app_name": "Large", "back": "Back", "add": "Add", "remove": "Remove", **{f"search_{n}": f"Search {n}" for n in numbers}}
    _write(res / "values/strings.xml", "<resources>\n" + "".join(f'    <string name="{k}">{v}</string>\n' for k, v in strings.items())
           + "</resources>\n")
    for name in ("common/Money", "common/Labelled", "common/Header"):
        _write(source / f"{name}.{extension}", templates[name])
    for i, n in enumerate(numbers, 1):
        for name in ("Item", "Repository", "State", "Screen"):
            _write(source / f"f{n}/{name}{n}.{extension}", _fill(templates[name], i))
        _write(res / f"layout/screen_{n}.xml", LAYOUT.replace("@N@", n))
        if i % 3 == 0:
            _write(test / f"f{n}/Repository{n}Test.{extension}", _fill(templates["Test"], i))
    end = "" if kotlin else ";"
    case = "            {} -> Screen{}(this, back)" if kotlin else "            case {}: return new Screen{}(this, back);"
    _write(source / f"MainActivity.{extension}", templates["MainActivity"].replace("@COUNT@", str(FEATURES))
           .replace("@IMPORTS@", "\n".join(f"import {PACKAGE}.f{n}.Screen{n}{end}" for n in numbers))
           .replace("@CASES@", "\n".join(case.format(int(n), n) for n in numbers)))
    if tool == "gradle":
        for name in ("settings.gradle.kts", "gradle.properties"):
            shutil.copy(HERE / "reference-bookmarks/gradle" / name, target / name)
        with open(target / "gradle.properties", "a") as f:
            f.write("org.gradle.configuration-cache=true\norg.gradle.caching=true\norg.gradle.parallel=true\n")
        _write(target / "build.gradle.kts", GRADLE.replace("@KOTLIN@", GRADLE_KOTLIN if kotlin else ""))
    else:
        _write(target / "jeka.properties", JEKA.replace("@CLASSPATH@", " & dev.jeka:kotlin-plugin" if kotlin else "")
               + ("@kotlin=on\n" if kotlin else ""))
        _write(target / "jeka.project.deps", JEKA_DEPS)


def _fill(template, i):
    """The lines starting with '#' are for the features which use the one before: all but the first."""
    lines = [line.removeprefix("#") for line in template.split("\n") if i > 1 or not line.startswith("#")]
    return "\n".join(lines).replace("@N@", f"{i:02}").replace("@P@", f"{i - 1:02}")


def _write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)
