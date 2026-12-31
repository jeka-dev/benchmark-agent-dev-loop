#!/usr/bin/env python3
"""Time of the builds of large Android applications, with JeKa and with Gradle, without any agent: no token needed.

    ./android/bench_android.py build
    ./android/build_times.py --out android/build-times                    # Kotlin and Compose
    ./android/build_times.py --app views --out android/build-times-views  # the same application in Kotlin and in Java
"""
import argparse
import hashlib
import json
import statistics
import subprocess
import sys
import tempfile
import time
from pathlib import Path

HERE = Path(__file__).parent
sys.path[:0] = [str(HERE.parent), str(HERE)]
import bench  # noqa: E402
import large_app  # noqa: E402
import views_app  # noqa: E402

bench.PREFIX = "agentbench-android"

SOURCES = "src/main/kotlin/com/example/large"
JEKA = "jeka project: test pack"
GRADLE = "./gradlew testDebugUnitTest assembleDebug"
OFF = " -Djeka.kotlin.compiler.incremental=false"
JAVA_ON = " -D@project.compilation.incremental=true"  # experimental, off by default


def replace(root, path, old, new):
    file = root / path
    text = file.read_text()
    assert text.count(old) == 1, (path, old)
    file.write_text(text.replace(old, new))


def change_line(file, mark, line):
    text = file.read_text().split("\n")
    assert sum(mark in x for x in text) == 1, (file, mark)
    file.write_text("\n".join(line if mark in x else x for x in text))


class ComposeApp:
    """The edits of large_app. `i` makes each one different, so that no cache has its result."""
    label, bad = "", ("Bad.kt", "package com.example.large\n\nval bad{i}: Int = \"text\"\n")

    def __init__(self, root, tool):
        self.root, self.sources = root, root / SOURCES
        large_app.generate(root, tool)

    def body(self, i):
        change_line(self.sources / "f50/Repository50.kt", "fun size()", f"    fun size() = items.size + {5000 + i}")

    def screen(self, i):
        change_line(self.sources / "f50/Screen50.kt", "Header(\"", f'        Header("Feature 50, {i}", onBack)')

    def model(self, i):
        replace(self.sources, "f50/Item50.kt", "    val tags: Set<String>", f"    val field{i}: Int = {i},\n    val tags: Set<String>")

    def common(self, i):
        replace(self.sources, "common/Money.kt", "data class Money(val cents: Long", f"data class Money(val cents: Long, val field{i}: Int = 0")

    def test(self, i):
        replace(self.root, "src/test/kotlin/com/example/large/f51/Repository51Test.kt", "    @Test\n    fun totals()",
                f"    @Test\n    fun added{i}() = assertEquals({i}, {i})\n\n    @Test\n    fun totals()")


class KotlinApp(ComposeApp):
    """The same edits in views_app: a member is added in the body of a class, as Java has no default value for a parameter."""
    label = "Kotlin: "

    def __init__(self, root, tool):
        self.root, self.sources = root, root / SOURCES
        views_app.generate(root, tool, "kotlin")

    def body(self, i):
        change_line(self.sources / "f50/Repository50.kt", "fun size()", f"        fun size() = items.size + {5000 + i}")

    def screen(self, i):
        change_line(self.sources / "f50/Screen50.kt", "Header.show(", f'        Header.show(this, "Feature 50, {i}", onBack)')

    def model(self, i):
        replace(self.sources, "f50/Item50.kt", "    val isDone get()", f"    var field{i}: Int = {i}\n\n    val isDone get()")

    def common(self, i):
        replace(self.sources, "common/Money.kt", "    fun format()", f"    var field{i}: Int = {i}\n\n    fun format()")


class JavaApp(ComposeApp):
    label = "Java: "
    bad = ("Bad.java", "package com.example.large;\n\nclass Bad {{\n    int bad{i} = \"text\";\n}}\n")

    def __init__(self, root, tool):
        self.root, self.sources = root, root / SOURCES.replace("kotlin", "java")
        views_app.generate(root, tool, "java")

    def body(self, i):
        change_line(self.sources / "f50/Repository50.java", "return items.size() +", f"            return items.size() + {5000 + i};")

    def screen(self, i):
        change_line(self.sources / "f50/Screen50.java", "Header.show(", f'        Header.show(this, "Feature 50, {i}", onBack);')

    def member(self, file, before, i):
        replace(self.sources, file, before, f"    private int field{i} = {i};\n\n    public int getField{i}() {{\n        return field{i};\n    }}\n\n"
                f"    public void setField{i}(int value) {{\n        field{i} = value;\n    }}\n\n" + before)

    def model(self, i):
        self.member("f50/Item50.java", "    public boolean isDone()", i)

    def common(self, i):
        self.member("common/Money.java", "    public String format()", i)

    def test(self, i):
        replace(self.root, "src/test/java/com/example/large/f51/Repository51Test.java", "    @Test\n    public void totals()",
                f"    @Test\n    public void added{i}() {{\n        assertEquals({i}, {i});\n    }}\n\n    @Test\n    public void totals()")


APPS = {"compose": [ComposeApp], "views": [KotlinApp, JavaApp]}

CHANGES = [
    ("Nothing changed", None),
    ("Body of a function", "body"),
    ("A screen", "screen"),
    ("Field added to a class, used by a few files", "model"),
    ("Field added to a class, used everywhere", "common"),
    ("A unit test", "test"),
]


class Project:
    def __init__(self, tool, app):
        self.tool = tool
        self.root = Path(tempfile.mkdtemp(prefix=f"large-{tool}-"))
        self.app = app(self.root, tool)
        subprocess.run(["chmod", "-R", "a+rwX", self.root], check=True)
        self.name = f"build-times-{tool}"
        subprocess.run(["docker", "rm", "-f", self.name], capture_output=True)
        subprocess.run(["docker", "run", "-d", "--init", "--name", self.name, "-v", f"{self.root}:/work", "-w", "/work", "--entrypoint",
                        "sleep", bench.image(tool), "infinity"], check=True, stdout=subprocess.DEVNULL)

    def run(self, command, fails=False):
        start = time.time()
        p = subprocess.run(["docker", "exec", self.name, "bash", "-c", command], capture_output=True, text=True)
        seconds = time.time() - start
        if (p.returncode != 0) != fails:
            print((p.stdout + p.stderr)[-6000:])
            raise SystemExit(f"{self.tool}: '{command}' exited with {p.returncode}")
        return seconds

    def classes(self):
        script = "find jeka-output/classes -name '*.class' | sort | xargs sha1sum"
        out = subprocess.run(["docker", "exec", self.name, "bash", "-c", script], capture_output=True, text=True, check=True).stdout
        return hashlib.sha1(out.encode()).hexdigest(), out.count("\n")

    def close(self):
        subprocess.run(["docker", "rm", "-f", self.name], capture_output=True)


def measure(tool, runs, app):
    """Returns the times by column, then by line."""
    project, result, counter = Project(tool, app), {}, 0

    def note(column, line, seconds):
        column = app.label + column
        result.setdefault(column, {}).setdefault(line, []).append(round(seconds, 1))
        print(f"{column:28} {line:46} {seconds:6.1f} s", flush=True)

    others = {ComposeApp: [("JeKa, not incremental", JEKA + OFF)], JavaApp: [("JeKa, incremental", JEKA + JAVA_ON)]}
    columns = [("JeKa", JEKA), *others.get(app, [])] if tool == "jeka" else [("Gradle", GRADLE)]
    main = columns[0][0]
    if tool == "gradle":
        project.run("gradle -q wrapper")
    note(main, "First build, downloads included", project.run(columns[0][1]))
    for column, command in columns:
        for _ in range(2):
            clean = command + " --clean" if tool == "jeka" else "./gradlew clean > /dev/null && " + command + " --no-build-cache"
            note(column, "Clean build", project.run(clean))
        for line, change in CHANGES:
            for _ in range(runs):
                if change:
                    getattr(project.app, change)(counter)
                    counter += 1
                note(column, line, project.run(command))
        # An error, then its correction
        for _ in range(runs):
            bad = project.app.sources / app.bad[0]
            bad.write_text(app.bad[1].format(i=counter))
            counter += 1
            note(column, "Compilation error", project.run(command, fails=True))
            bad.unlink()
            note(column, "Error corrected", project.run(command))
    if tool == "gradle":  # as an agent or a CI which doesn't keep the daemon
        for _ in range(runs):
            project.run("./gradlew --stop")
            project.app.body(counter)
            counter += 1
            note("Gradle, daemon stopped", "Body of a function", project.run(GRADLE))
    else:
        project.app.body(counter)
        project.run(columns[-1][1] if app is JavaApp else JEKA)
        incremental = project.classes()
        project.run(JEKA + " --clean")
        clean = project.classes()
        print(f"classes of the incremental build and of a clean one: {incremental}, {clean}")
        assert incremental == clean
    project.close()
    return result


def report(results, runs, name):
    columns = list(results)
    lines = list(dict.fromkeys(line for c in columns for line in results[c]))
    files = 3 + 4 * large_app.FEATURES + 1
    title = f"{files} Kotlin files" if name == "compose" else f"the same application of {files} source files in Kotlin and in Java"
    text = [f"Median time of a build, in seconds: {title}, tests and APK. {runs} builds per line.", "",
            "| Change since the last build | " + " | ".join(columns) + " |", "|---|" + "---:|" * len(columns)]
    for line in lines:
        cells = [f"{statistics.median(results[c][line]):.1f}" if line in results[c] else "" for c in columns]
        text.append(f"| {line} | " + " | ".join(cells) + " |")
    return "\n".join(text) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--tools", nargs="+", default=["jeka", "gradle"], choices=["jeka", "gradle"])
    parser.add_argument("--app", default="compose", choices=APPS)
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    results = {}
    for app in APPS[args.app]:
        for tool in args.tools:
            results.update(measure(tool, args.runs, app))
    text = report(results, args.runs, args.app)
    print(text)
    print("JSON " + json.dumps(results))
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
        (args.out / "report.md").write_text(text)
        (args.out / "times.json").write_text(json.dumps(results, indent=1) + "\n")


if __name__ == "__main__":
    main()
