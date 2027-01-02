"""Scenario "antennapod": five changes the authors of AntennaPod made, asked to an agent on the whole application.

The project is the application at the commit BASE, as its authors build it with Gradle, or as its port builds it with JeKa: the
same code. Each step is checked with the unit tests the authors wrote for this change, which the agent doesn't see, in a new
container.
"""
import json
import pathlib
import re
import shutil
import subprocess
import tempfile
import uuid
import xml.etree.ElementTree as ET
import zipfile

import bench
import downloads

HERE = pathlib.Path(__file__).resolve().parent
UPSTREAM, BASE = "https://github.com/AntennaPod/AntennaPod", "69ed9d1822056030546153aca978a64567703164"
PORT, PORT_REF = "https://github.com/jeka-dev/port-AntennaPod", "3f8842f662b1edf5f38dd1e4b85f49c2991b349e"
# By step: commit of the authors, those it needs in the reference solution, modules with its tests
STEPS = {
    1: ("4dbfe0af1c15c348c83a5ce7d4a185d6954412f2", (), ("parser/feed",)),
    2: ("682c97ea5403f17bee4633210e5ba1eeaf24c08f", (), ()),
    3: ("916912d6b30a831e047cf97ced453dcef02b7935", (), ("playback/service",)),
    4: ("0c6697b26fb599ce3a8a4dc014bd86ceb0bec6a2", (), ("net/download/service",)),
    5: ("b864fe16dc7a86e6663f57d42afffb54be64aeb6", ("7d82e0e9b4fd44ff76bd7b5a6071bdb29c8f4bd6",), ("net/common", "app")),
}
OKHTTP = "5.4.0"
LEFT_OUT = ("app-wearos", ".github", ".idea", "scripts", "README.md", "CONTRIBUTING.md", "AGENTS.md", "JEKA_PORT.md", "bench")
BUILD_FILES = re.compile(r"(^|/)(build\.gradle|jeka\.properties|jeka\.project\.deps|jeka-src/.*|\.gitignore|CLAUDE\.md)$|"
                         r"^(gradle/.*|gradlew(\.bat)?|[a-zA-Z]+\.gradle|gradle\.properties)$")
WARM_UP = {"jeka": "jeka project: test pack",
           "gradle": "./gradlew :app:assembleFreeDebug testFreeDebugUnitTest testDebugUnitTest && ./gradlew --stop"}
ALL_TESTS = {"jeka": "jeka project: test", "gradle": "./gradlew testFreeDebugUnitTest testDebugUnitTest"}
APK = {"jeka": "(cd app && jeka project: pack)", "gradle": "./gradlew :app:assembleFreeDebug"}
WITHOUT_FLAVOR = {"parser/feed"}


def module_tests(tool, module):
    if tool == "jeka":
        return f"(cd {module} && jeka project: test)"
    return f"./gradlew :{module.replace('/', ':')}:test{'' if module in WITHOUT_FLAVOR else 'Free'}DebugUnitTest"


def git(repo, *args, **options):
    return subprocess.run(["git", "-c", "safe.directory=*", "-C", str(repo), *args], check=True, stdout=subprocess.PIPE, **options).stdout


def upstream():
    """A clone of AntennaPod, on the host only."""
    repo = pathlib.Path(tempfile.gettempdir()) / "bench-antennapod-upstream"
    if not (repo / "HEAD").exists():
        part = repo.with_suffix(".part")
        shutil.rmtree(part, ignore_errors=True)
        subprocess.run(["git", "clone", "-q", "--bare", "--single-branch", "--shallow-since=2026-12-01", UPSTREAM, str(part)], check=True)
        part.rename(repo)
    return repo


def export(repo, commit, target):
    target.mkdir(parents=True)
    subprocess.run(["tar", "x", "-C", str(target)], input=git(repo, "archive", commit), check=True)
    for name in LEFT_OUT:
        path = target / name
        if path.is_dir():
            shutil.rmtree(path)
        else:
            path.unlink(missing_ok=True)


def configure(cfg):
    """The settings of this scenario, on top of config.json."""
    # The dependencies are downloaded already, except those of OkHttp 5. Without GitHub: the changes of the authors are there.
    cfg["allowed_hosts"] = [h for h in cfg["allowed_hosts"] if not h.endswith(("github.com", "githubusercontent.com"))]
    cfg["limits"] = {**cfg["limits"], "minutes": 180}
    cfg["antennapod"] = {"upstream": BASE, "port": PORT_REF}
    if "gradle" in cfg["tools"]:
        cfg["tools"]["gradle"]["version"] = "9.3.1"  # the one of the project
    for tool in cfg["tools"].values():
        tool.pop("note", None)
    # All the tests of a project of this size may take more than the 10 minutes of Claude Code
    bench.RUN_OPTIONS = [*bench.RUN_OPTIONS, "-e", "BASH_DEFAULT_TIMEOUT_MS=600000", "-e", "BASH_MAX_TIMEOUT_MS=1800000"]
    bench.build_checks, bench.clean, bench.prepare = build_checks, clean, prepare


def prepare(agent, tool):
    """The project was just built and tested. The files of an image lose the precision of their dates, so that JeKa compiles
    everything once more. No process is left running."""
    command = f"{ALL_TESTS[tool]} && {APK[tool]} && {ALL_TESTS[tool]}" + (" && ./gradlew --stop" if tool == "gradle" else "")
    r = bench.docker("exec", "-w", "/work", agent, "bash", "-c", command, check=False)
    if r.returncode:
        raise RuntimeError(f"the first build failed: {r.stdout[-2000:]}")


def accept(app, out, step):
    """Everything is checked by build_checks, which has the container and the tool."""
    return {"accepted": True, "reason": None, "checks": []}


def project(tool, target):
    """Writes the project given to the agents."""
    if tool == "gradle":
        export(upstream(), BASE, target)
        settings = target / "settings.gradle"
        settings.write_text(settings.read_text(encoding="utf-8").replace("include ':app-wearos'\n", ""), encoding="utf-8")
    else:
        with tempfile.TemporaryDirectory() as repo:
            subprocess.run(["git", "init", "-q", repo], check=True)
            git(repo, "fetch", "-q", "--depth", "1", PORT, PORT_REF)
            export(repo, "FETCH_HEAD", target)
    text = (HERE / "antennapod/CLAUDE.md").read_text(encoding="utf-8")
    commands = (HERE / f"antennapod/commands-{tool}.md").read_text(encoding="utf-8").strip()
    (target / "CLAUDE.md").write_text(text.replace("@COMMANDS@", commands), encoding="utf-8")


def sources(root):
    """What both tools must have in common."""
    return {str(p.relative_to(root)): p.read_bytes() for p in root.rglob("*")
            if p.is_file() and not p.is_symlink() and not BUILD_FILES.search(str(p.relative_to(root)))}


def check_same_sources():
    with tempfile.TemporaryDirectory() as tmp:
        trees = []
        for tool in ("jeka", "gradle"):
            project(tool, pathlib.Path(tmp) / tool)
            trees.append(sources(pathlib.Path(tmp) / tool))
        differ = sorted(k for k in trees[0].keys() | trees[1].keys() if trees[0].get(k) != trees[1].get(k))
        if differ or not trees[0]:
            raise SystemExit(f"The two projects don't have the same code: {differ[:20]}")
        print(f"The two projects have the same {len(trees[0])} files, build files aside.", flush=True)


def build_image(tool, base):
    with tempfile.TemporaryDirectory() as tmp:
        context = pathlib.Path(tmp)
        project(tool, context / "project")
        subprocess.run(["docker", "build", "-t", bench.image(tool), "--build-arg", f"BASE={base}", "--build-arg",
                        f"WARM_UP={WARM_UP[tool]}", "--build-arg", f"DOWNLOADS={downloads.ANTENNAPOD[tool]}",
                        "--build-context", f"downloads={downloads.folder('antennapod-' + tool)}",
                        "-f", str(HERE / "antennapod/Dockerfile"), str(context)], check=True)
    downloads.save(bench.image(tool), downloads.ANTENNAPOD[tool], "antennapod-" + tool)


def changed(commit, tests):
    """Files of a commit, with their content: its unit tests, or the rest."""
    repo = upstream()
    names = git(repo, "diff", "--name-only", f"{commit}^", commit, text=True).split()
    return {n: git(repo, "show", f"{commit}:{n}") for n in names if ("/src/test/" in n) == tests}


def add_author_tests(app, step):
    """Overwrites the tests with those of the authors, up to this step. Returns the names of the classes of this step."""
    names = set()
    for n in range(1, step + 1):
        tests = changed(STEPS[n][0], True)
        for path, content in tests.items():
            (app / path).parent.mkdir(parents=True, exist_ok=True)
            (app / path).write_bytes(content)
        names = {pathlib.PurePath(p).stem for p in tests}
    return names


def apply_reference(tool, app, step):
    """The change of the authors, without its tests."""
    commit, needed, _ = STEPS[step]
    for c in (*needed, commit):
        patch = git(upstream(), "diff", "--binary", f"{c}^", c, "--", ".", ":!*/src/test/*",
                    *([":!gradle/libs.versions.toml"] if tool == "jeka" else []))
        if patch:
            subprocess.run(["git", "apply", "-"], cwd=app, input=patch, check=True)
    if tool == "jeka" and step == 2:
        for path in app.rglob("jeka.project.deps"):
            path.write_text(re.sub(r"(com\.squareup\.okhttp3:[\w-]+):4\.12\.0", rf"\1:{OKHTTP}", path.read_text(encoding="utf-8")), encoding="utf-8")


def cases(app):
    """By test class: number of tests, and of those which didn't pass."""
    found = {}
    for path in app.rglob("TEST-*.xml"):
        for case in ET.parse(path).getroot().iter("testcase"):
            total = found.setdefault(case.get("classname", "").split(".")[-1], [0, 0])
            total[0] += 1
            total[1] += any(case.find(k) is not None for k in ("failure", "error"))
    return found


def okhttp_versions(apk):
    """Versions of OkHttp in the code of the APK: its user agent."""
    with zipfile.ZipFile(apk) as z:
        code = b"".join(z.read(n) for n in z.namelist() if re.fullmatch(r"classes\d*\.dex", n))
    return sorted({m.decode() for m in re.findall(rb"okhttp/(\d+\.\d+\.\d+)", code)})


def verify(tool, sources_dir, step, log):
    """Builds and tests the project in a new container, with the tests of the authors. Returns the checks."""
    work = pathlib.Path(tempfile.mkdtemp())
    app, box = work / "app", f"{bench.PREFIX}-check-{uuid.uuid4().hex[:8]}"
    output = bench.NOT_SOURCES.union(bench.BUILD_OUTPUT[tool])
    try:
        shutil.copytree(sources_dir, app, symlinks=True, ignore=lambda d, names: [
            n for n in names if n in output and "src" not in pathlib.Path(d).relative_to(sources_dir).parts])
        expected = add_author_tests(app, step)
        everything = step in (2, len(STEPS))
        tests = ALL_TESTS[tool] if everything else " && ".join(module_tests(tool, m) for m in STEPS[step][2])
        bench.docker("run", "-d", "--init", "--name", box, bench.image(tool), "sleep", "infinity")
        # The outputs of the image are left out: only those of this build are read
        bench.docker("exec", box, "bash", "-c", "find /work -mindepth 1 -delete")
        bench.supply(box, "/work", app)
        checks, logs = [], []
        for name, command in (("the unit tests pass", tests), ("the debug app builds", APK[tool])):
            r = subprocess.run(["docker", "exec", "-w", "/work", box, "timeout", "1800", "bash", "-c", command],
                               stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
            logs.append(f"===== {command}: exit code {r.returncode}\n{r.stdout[-12000:]}")
            checks.append({"name": name, "ok": r.returncode == 0, "detail": "" if r.returncode == 0 else f"exit code {r.returncode}"})
        built = work / "built"
        bench.docker("cp", f"{box}:/work/.", str(built))
        ran = cases(built)
        for name in sorted(expected):
            total, failed = ran.get(name, (0, 0))
            checks.append({"name": f"tests of the authors: {name}", "ok": total > 0 and not failed, "detail": f"{total} tests, {failed} failed"})
        if step >= 2:
            apks = [p for p in (built / "app").rglob("*.apk") if "androidTest" not in p.name]
            versions = [okhttp_versions(p) for p in apks]
            checks.append({"name": f"only OkHttp {OKHTTP} is in the app", "ok": versions == [[OKHTTP]], "detail": str(versions)})
        log.write_text(bench.redact("\n".join(logs)), encoding="utf-8")
        return checks
    finally:
        bench.docker("rm", "-f", box, check=False)
        shutil.rmtree(work, ignore_errors=True)


def build_checks(agent, tool, out, step):
    checks = verify(tool, out / "app", step, out / "build-checks.txt")
    changes = git(out / "app", "diff", "--name-only", "base", text=True).split() + \
        git(out / "app", "ls-files", "--others", "--exclude-standard", text=True).split()
    if step != 2:
        module_dirs = STEPS[step][2]
        ok = any("/src/test/" in c and c.startswith(tuple(m + "/" for m in module_dirs)) for c in changes)
        checks.append({"name": "the agent wrote unit tests", "ok": ok, "detail": ""})
    return checks


def clean(app, tool):
    """Keeps the changes of the agent since the start, not the application."""
    git(app, "add", "-A")
    patch = git(app, "diff", "--cached", "--binary", "base")
    shutil.rmtree(app)
    app.mkdir()
    (app / "changes.patch").write_bytes(patch)


def smoke(cfg, tool):
    """For each step, the tests of the authors must fail without their change, and pass with it. Builds as the agents do, without
    any agent, in the closed network."""
    check_same_sources()
    rid = uuid.uuid4().hex[:8]
    net, gw, box = (f"{bench.PREFIX}-{x}-{rid}" for x in ("net", "gw", "box"))
    problems, work = [], pathlib.Path(tempfile.mkdtemp())
    try:
        ip = bench.start_gateway(cfg, gw, net, True)
        hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
        bench.docker("run", "-d", "--init", "--name", box, "--network", net, *bench.RUN_OPTIONS, *hosts, bench.image(tool), "sleep", "infinity")
        app = work / "app"
        project(tool, app)

        def execute(command):
            r = subprocess.run(["docker", "exec", "-w", "/work", box, "bash", "-c", f"time {{ {command}; }}"], stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, text=True, errors="replace")
            took = re.search(r"real\s+(\S+)", r.stdout)
            seen = {k: len(re.findall(k, r.stdout)) for k in ("compiled successfully", "classes are up to date", "TESTS PASSED",
                                                              "Tests are up to date", r"\d+ executed", r"\d+ up-to-date")}
            print(f"  {command}: exit code {r.returncode}, {took and took[1]}, { {k: n for k, n in seen.items() if n} }",
                  *re.findall(r"\d+ actionable tasks.*", r.stdout), flush=True)
            if r.returncode:
                problems.append(f"{command}:\n{r.stdout[-5000:]}")

        prepare(box, tool)
        print("In the closed network, nothing changed", flush=True)
        for command in ("claude --version", APK[tool], ALL_TESTS[tool]):
            execute(command)
        for step in STEPS:
            print(f"Step {step}", flush=True)
            if step != 2:
                before = {c["name"]: c for c in verify(tool, app, step, work / "log.txt")}
                if before["the unit tests pass"]["ok"]:
                    problems.append(f"step {step}: the tests of the authors pass without their change")
            apply_reference(tool, app, step)
            checks = verify(tool, app, step, work / "log.txt")
            print("  " + json.dumps(checks), flush=True)
            if not all(c["ok"] for c in checks):
                problems.append(f"step {step}: {[c for c in checks if not c['ok']]}\n{(work / 'log.txt').read_text(encoding='utf-8')[-9000:]}")
            # As an agent: the same change in the project of the image, then the commands of CLAUDE.md
            bench.supply(box, "/work", app)
            for command in [module_tests(tool, m) for m in STEPS[step][2]] or [ALL_TESTS[tool]]:
                execute(command)
            execute(APK[tool])
        refused = sorted({x["refused"] or "?" for x in map(json.loads, bench.docker("logs", gw).stdout.splitlines()) if "refused" in x})
        print(f"{tool}: {'FAILED' if problems else 'ok'}, refused hosts: {refused}", *problems, sep="\n", flush=True)
    finally:
        bench.docker("rm", "-f", box, gw, check=False)
        bench.docker("network", "rm", net, check=False)
        shutil.rmtree(work, ignore_errors=True)
    if problems:
        raise SystemExit("Smoke test failed")
