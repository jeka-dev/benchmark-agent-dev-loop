#!/usr/bin/env python3
"""Time of the builds of a large Android application, with JeKa and with Gradle, without any agent: no token needed.

    ./android/bench_android.py build
    ./android/build_times.py --out android/build-times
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

bench.PREFIX = "agentbench-android"

SOURCES = "src/main/kotlin/com/example/large"
JEKA = "jeka project: test pack"
GRADLE = "./gradlew testDebugUnitTest assembleDebug"
OFF = " -Djeka.kotlin.compiler.incremental=false"


def replace(root, path, old, new):
    file = root / path
    text = file.read_text()
    assert text.count(old) == 1, (path, old)
    file.write_text(text.replace(old, new))


# A change for each kind of edit. `i` makes each one different, so that no cache has its result.
def body(root, i):
    file = root / SOURCES / "f50/Repository50.kt"
    lines = [f"    fun size() = items.size + {5000 + i}" if "fun size()" in x else x for x in file.read_text().split("\n")]
    file.write_text("\n".join(lines))


def screen(root, i):
    file = root / SOURCES / "f50/Screen50.kt"
    lines = [f'        Header("Feature 50, {i}", onBack)' if "Header(\"" in x else x for x in file.read_text().split("\n")]
    file.write_text("\n".join(lines))


def model(root, i):
    replace(root, f"{SOURCES}/f50/Item50.kt", "    val tags: Set<String>", f"    val field{i}: Int = {i},\n    val tags: Set<String>")


def common(root, i):
    replace(root, f"{SOURCES}/common/Money.kt", "data class Money(val cents: Long",
            f"data class Money(val cents: Long, val field{i}: Int = 0")


def test(root, i):
    replace(root, "src/test/kotlin/com/example/large/f51/Repository51Test.kt", "    @Test\n    fun totals()",
            f"    @Test\n    fun added{i}() = assertEquals({i}, {i})\n\n    @Test\n    fun totals()")


CHANGES = [
    ("Nothing changed", None),
    ("Body of a function", body),
    ("A screen", screen),
    ("Field added to a class, used by a few files", model),
    ("Field added to a class, used everywhere", common),
    ("A unit test", test),
]


class Project:
    def __init__(self, tool):
        self.tool = tool
        self.root = Path(tempfile.mkdtemp(prefix=f"large-{tool}-"))
        large_app.generate(self.root, tool)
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


def measure(tool, runs):
    """Returns the times by column, then by line."""
    project, result, counter = Project(tool), {}, 0

    def note(column, line, seconds):
        result.setdefault(column, {}).setdefault(line, []).append(round(seconds, 1))
        print(f"{column:28} {line:46} {seconds:6.1f} s", flush=True)

    columns = [("JeKa", JEKA), ("JeKa, not incremental", JEKA + OFF)] if tool == "jeka" else [("Gradle", GRADLE)]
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
                    change(project.root, counter)
                    counter += 1
                note(column, line, project.run(command))
        # An error, then its correction
        for _ in range(runs):
            bad = project.root / SOURCES / "Bad.kt"
            bad.write_text(f"package com.example.large\n\nval bad{counter}: Int = \"text\"\n")
            counter += 1
            note(column, "Compilation error", project.run(command, fails=True))
            bad.unlink()
            note(column, "Error corrected", project.run(command))
    if tool == "gradle":  # as an agent or a CI which doesn't keep the daemon
        for _ in range(runs):
            project.run("./gradlew --stop")
            body(project.root, counter)
            counter += 1
            note("Gradle, daemon stopped", "Body of a function", project.run(GRADLE))
    else:
        body(project.root, counter)
        project.run(JEKA)
        incremental = project.classes()
        project.run(JEKA + " --clean")
        clean = project.classes()
        print(f"classes of the incremental build and of a clean one: {incremental}, {clean}")
        assert incremental == clean
    project.close()
    return result


def report(results, runs):
    columns = [c for c in ("JeKa", "JeKa, not incremental", "Gradle", "Gradle, daemon stopped") if c in results]
    lines = list(dict.fromkeys(line for c in columns for line in results[c]))
    files = 3 + 4 * large_app.FEATURES + 1
    text = [f"Median time of a build, in seconds: {files} Kotlin files, tests and APK. {runs} builds per line.", "",
            "| Change since the last build | " + " | ".join(columns) + " |", "|---|" + "---:|" * len(columns)]
    for line in lines:
        cells = [f"{statistics.median(results[c][line]):.1f}" if line in results[c] else "" for c in columns]
        text.append(f"| {line} | " + " | ".join(cells) + " |")
    return "\n".join(text) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--tools", nargs="+", default=["jeka", "gradle"], choices=["jeka", "gradle"])
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    results = {}
    for tool in args.tools:
        results.update(measure(tool, args.runs))
    text = report(results, args.runs)
    print(text)
    print("JSON " + json.dumps(results))
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
        (args.out / "report.md").write_text(text)
        (args.out / "times.json").write_text(json.dumps(results, indent=1) + "\n")


if __name__ == "__main__":
    main()
