#!/usr/bin/env python3
"""End-to-end benchmark: a naive AI agent creates then evolves the same application with JeKa, Maven and Gradle.

  bench.py build                     build the Docker images
  bench.py smoke                     check the images and the closed network with real builds, without any agent
  bench.py run    --campaign NAME    run what is missing in the campaign (safe to stop and restart)
  bench.py report --campaign NAME    write report.md and runs.csv

Needs Docker and Python 3.9+, and ANTHROPIC_API_KEY or CLAUDE_CODE_OAUTH_TOKEN in the environment.
"""
import argparse
import base64
import collections
import csv
import datetime
import hashlib
import json
import os
import pathlib
import queue
import random
import re
import shlex
import shutil
import statistics
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
import uuid
import xml.etree.ElementTree as ET
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "acceptance"))
import acceptance  # noqa: E402

SECRETS = ("ANTHROPIC_API_KEY", "CLAUDE_CODE_OAUTH_TOKEN")
SERIES = ("closed", "open")
API_HOST = "api.anthropic.com"
SCENARIO = ROOT / "scenario"  # this one, RESULTS, STEPS, PREFIX and RUN_OPTIONS are replaced by android/bench_android.py
RESULTS = ROOT / "results"
RUN_OPTIONS = []  # of `docker run`, for the agent's container
STEPS = [p.stem for p in sorted(SCENARIO.glob("[0-9]-*.md"))]
# Of the measured tool only: with Maven, "build" may hold sources of the agent.
BUILD_OUTPUT = {"jeka": ("jeka-output",), "maven": ("target",), "gradle": ("build",)}
NOT_SOURCES = {".git", ".gradle", ".jeka-work"}
PREFIX = "agentbench"


def docker(*args, check=True, **kw):
    r = subprocess.run(["docker", *args], capture_output=True, text=True, **kw)
    if check and r.returncode:
        raise RuntimeError(f"docker {' '.join(args[:2])}: {r.stderr.strip()}")
    return r


# ---------------------------------------------------------------- images

# "gradle8" is an old version of Gradle: same commands, same Docker stage. Not in the usual campaigns: see --gradle8.
TOOLS = ("jeka", "maven", "gradle", "gradle8")


def kind(tool):
    return "gradle" if tool == "gradle8" else tool


def image(tool):
    return f"{PREFIX}-{tool}"


def build(cfg, tools=None):
    common = ["--build-arg", f"JAVA_VERSION={cfg['java_version']}",
              "--build-arg", f"CLAUDE_CODE_VERSION={cfg['claude_code_version']}", "-f", str(ROOT / "docker/Dockerfile")]
    for target in [*(tools or cfg["tools"]), "eval", "gateway"]:
        tool = cfg["tools"].get(target, {})
        extra = ["--build-arg", f"TOOL_VERSION={tool['version']}"] if tool else []
        stage = kind(target)
        if tool.get("ref"):
            stage = target + ("-snapshot" if tool.get("snapshot") else "-source")
            extra += ["--build-arg", f"JEKA_REF={tool['ref']}"]
        print(f"== image {target}", flush=True)
        subprocess.run(["docker", "build", "--target", stage, "-t", image(target), *common, *extra,
                        str(ROOT / "gateway")], check=True)


# ---------------------------------------------------------------- commands of the agent

SEGMENT = re.compile(r"&&|\|\||[;\n|]")
TOOL_NAMES = {"mvn": "maven", "mvnw": "maven", "gradle": "gradle", "gradlew": "gradle", "jeka": "jeka"}
# the last one is printed by JeKa
FAILURE = re.compile(r"BUILD FAILURE|BUILD FAILED|FAILURE: Build failed|If this originates from a bug, please report the issue")


def classify(command):
    """'build', 'help' (documentation of a build tool), 'web' or 'other', from a shell command."""
    kinds = set()
    for seg in SEGMENT.split(command):
        seg = seg.strip(" \t(){}")  # "(time mvn package)"
        try:
            words = shlex.split(seg, comments=True)
        except ValueError:
            words = seg.split()
        while words and (re.match(r"^\w+=", words[0]) or words[0] in ("timeout", "time", "env", "nohup", "sudo", "command")
                         or re.match(r"^\d+[smh]?$", words[0])):
            words = words[1:]
        if not words:
            continue
        name = os.path.basename(words[0])
        rest = words[1:]
        if name in ("curl", "wget") or (name == "git" and "clone" in rest):
            if re.search(r"https?://(?!localhost|127\.0\.0\.1)", seg):
                kinds.add("web")
        elif name in TOOL_NAMES:
            if name == "jeka" and any(w.startswith("http") for w in rest):
                kinds.add("web")
            is_help = not rest or any(
                w in ("--help", "-h", "--doc", "-?", "--version", "-v", "-V", "help", "tasks", "properties") and
                not (w == "-v" and name == "jeka") or w.startswith("help:") or w.startswith("--doc") or w.endswith("--doc")
                or w.startswith("--llms")  # the guide of JeKa
                for w in rest)
            kinds.add("help" if is_help else "build")
    for k in ("build", "help", "web"):
        if k in kinds:
            return k
    return "other"


def text_of(content):
    if isinstance(content, str):
        return content
    return "".join(b.get("text", "") for b in content or [] if isinstance(b, dict))


# A repository refusing the downloads of this machine, as told by curl, Gradle, Maven or JeKa
THROTTLED = re.compile(r"(?i)(status code|status|HTTP|HTTP/[\d.]+|error:?|central)\W{0,3}429\b|\b429\W{0,3}too many requests")


def throttled(events):
    """Why the downloads of the agent were refused, or None. Only meaningful for a step that failed."""
    for e in events:
        content = e["message"].get("content") if e.get("type") == "user" else None
        for b in content if isinstance(content, list) else []:
            if b.get("type") == "tool_result" and THROTTLED.search(text_of(b.get("content"))):
                return "a repository refused the downloads of this machine (HTTP 429)"
    return None


def analyse(events, previous=None):
    """Metrics of one step, from the stream-json events of Claude Code, each stamped on arrival with `_t` (seconds).

    `previous` is the raw modelUsage of the step before: when a resumed session reports cumulated figures, it is subtracted.
    """
    usage, pending, result = {}, {}, None
    calls, reads = collections.Counter(), collections.Counter()
    build_seconds, failed_builds, builds, web_commands = 0.0, 0, 0, []
    models = set()
    for e in events:
        if e.get("type") == "assistant":
            msg = e["message"]
            if msg.get("usage"):
                usage[msg.get("id")] = msg["usage"]  # repeated for each block of the same message
            if msg.get("model"):
                models.add(msg["model"])
            for b in msg.get("content") or []:
                if b.get("type") == "tool_use":
                    calls[b["name"]] += 1
                    cmd = (b.get("input") or {}).get("command", "")
                    kind = classify(cmd) if b["name"] == "Bash" else \
                        "web" if b["name"] in ("WebSearch", "WebFetch") else "other"
                    if b["name"] == "Bash" and re.search(r"https?://(?!localhost|127\.0\.0\.1)", cmd) and \
                            re.search(r"\b(curl|wget|git clone|jeka)\b", cmd):
                        web_commands.append(cmd[:300])
                    pending[b["id"]] = (kind, e["_t"])
        elif e.get("type") == "user":
            content = e["message"].get("content")
            for b in content if isinstance(content, list) else []:
                if b.get("type") != "tool_result" or b.get("tool_use_id") not in pending:
                    continue
                kind, start = pending.pop(b["tool_use_id"])
                out = text_of(b.get("content"))
                reads[kind] += len(out)
                if kind == "build":
                    builds += 1
                    build_seconds += e["_t"] - start
                    if b.get("is_error") or FAILURE.search(out):
                        failed_builds += 1
        elif e.get("type") == "result":
            result = e
    raw = (result or {}).get("modelUsage") or {}
    mu, cost = own_usage(raw, previous or {}, live_tokens(usage)["cache_read"])
    if mu:
        tokens = {"input": sum(m.get("inputTokens", 0) for m in mu.values()),
                  "cache_write": sum(m.get("cacheCreationInputTokens", 0) for m in mu.values()),
                  "cache_read": sum(m.get("cacheReadInputTokens", 0) for m in mu.values()),
                  "output": sum(m.get("outputTokens", 0) for m in mu.values())}
    else:  # stopped by the limit: no final event, output is a lower bound
        tokens = live_tokens(usage)
    tokens["thinking"] = sum(m.get("thinkingTokens", 0) for m in mu.values()) if mu else None  # already counted in output
    tokens["total"] = sum(tokens[k] for k in ("input", "cache_write", "cache_read", "output"))
    return {
        "tokens": tokens,
        "tokens_complete": bool(mu),
        "cost_usd": cost,
        "raw_model_usage": raw,
        "turns": (result or {}).get("num_turns") or len(usage),
        "tool_calls": sum(calls.values()), "tool_calls_by_name": dict(calls),
        "builds": builds, "failed_builds": failed_builds, "build_seconds": round(build_seconds, 1),
        "read_tokens_estimate": {k: round(v / 4) for k, v in reads.items()},
        "web_commands": web_commands,
        "models": sorted(models | set(mu)),
        "agent_error": bool((result or {}).get("is_error")),
        "agent_finished": result is not None,
    }


def own_usage(raw, previous, live_cache_read):
    """modelUsage and cost of this step only. The cache reads of the messages tell whether the figures are cumulated."""
    if not raw:
        return {}, None
    delta = {m: {k: v - (previous.get(m, {}).get(k) or 0) for k, v in u.items() if isinstance(v, (int, float))}
             for m, u in raw.items()}
    gap = lambda x: abs(sum(m.get("cacheReadInputTokens", 0) for m in x.values()) - live_cache_read)
    mu = delta if previous and all(v >= 0 for u in delta.values() for v in u.values()) and gap(delta) < gap(raw) else raw
    return mu, sum(m.get("costUSD", 0) for m in mu.values())


def live_tokens(usage):
    s = lambda k: sum(u.get(k) or 0 for u in usage.values())
    return {"input": s("input_tokens"), "cache_write": s("cache_creation_input_tokens"),
            "cache_read": s("cache_read_input_tokens"), "output": s("output_tokens")}


# ---------------------------------------------------------------- one run

def redact(line):
    for name in SECRETS:
        v = os.environ.get(name)
        if v:
            line = line.replace(v, "[REDACTED]")
    return line


def claude_command(cfg, series, prompt, session, first):
    cmd = ["claude", "-p", prompt, "--session-id" if first else "--resume", session,
           "--model", cfg["model"], "--effort", cfg["effort"],
           "--output-format", "stream-json", "--verbose", "--dangerously-skip-permissions",
           "--strict-mcp-config", "--disable-slash-commands"]
    if series == "closed":
        cmd += ["--disallowedTools", "WebSearch,WebFetch"]
    return cmd


def prompt_for(cfg, tool, step):
    text = (SCENARIO / f"{step}.md").read_text(encoding="utf-8").strip() \
        .replace("{tool}", cfg["tools"][tool]["label"])
    note = cfg["tools"][tool].get("note")
    return f"{text}\n\n{note}" if note and step == STEPS[0] else text


def start_gateway(cfg, name, net, internal):
    """Starts the gateway on the agent's network and returns its address there."""
    if internal:
        docker("network", "create", "--internal", net)
    else:
        docker("network", "create", net)
    docker("create", "--name", name, "-e", "ALLOWED_HOSTS=" + ",".join(cfg["allowed_hosts"]), image("gateway"))
    docker("network", "connect", net, name)
    docker("start", name)
    for _ in range(50):
        if '"ready"' in docker("logs", name).stdout:
            break
        time.sleep(0.2)
    else:
        raise RuntimeError("the gateway did not start")
    nets = json.loads(docker("inspect", name).stdout)[0]["NetworkSettings"]["Networks"]
    return nets[net]["IPAddress"]


def run_step(cfg, cmd, out, spent):
    """Runs the agent for one step, within what remains of the limits. Returns its events, its duration and the limit hit."""
    events, usage, stopped, start = [], {}, None, time.time()
    with open(out / "stderr.txt", "w", encoding="utf-8") as err, \
            open(out / "transcript.jsonl", "w", encoding="utf-8") as transcript:
        p = subprocess.Popen(cmd, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, stderr=err, text=True,
                             encoding="utf-8", errors="replace")
        lines = queue.Queue()

        def read():
            for line in p.stdout:
                lines.put((time.time(), line))
            lines.put(None)

        threading.Thread(target=read, daemon=True).start()
        end = None
        while True:
            try:
                item = lines.get(timeout=1)
            except queue.Empty:
                item = ()
            if item is None or end and time.time() - end > 30:  # a process left behind may keep the output open
                break
            if item:
                t, line = item
                try:
                    e = json.loads(redact(line))
                except ValueError:
                    e = {"type": "raw", "text": redact(line)}
                if not isinstance(e, dict):
                    e = {"type": "raw", "text": str(e)}
                e["_t"] = round(t - start, 2)
                transcript.write(json.dumps(e, ensure_ascii=False) + "\n")
                events.append(e)
                if e.get("type") == "assistant" and e["message"].get("usage"):
                    usage[e["message"].get("id")] = e["message"]["usage"]
                if e.get("type") == "result":
                    end = t
            if stopped is None and end is None:
                if spent["seconds"] + time.time() - start > cfg["limits"]["minutes"] * 60:
                    stopped = "time"
                elif spent["tokens"] + sum(live_tokens(usage).values()) > cfg["limits"]["tokens"]:
                    stopped = "tokens"
                if stopped:
                    p.terminate()
                    break
        if p.poll() is None:
            p.terminate()
        p.wait()
    text = (out / "stderr.txt").read_text(encoding="utf-8")
    (out / "stderr.txt").write_text(redact(text), encoding="utf-8")
    return events, (end or time.time()) - start, stopped


def downloads(log, start, end):
    """Package downloads seen by the gateway between two instants."""
    seen = [n for n in map(json.loads, log.splitlines()) if n.get("bytes") and n["host"] != API_HOST
            and int(start) <= n["t"] <= int(end)]
    return {"download_seconds": len({n["t"] for n in seen}), "download_mb": round(sum(n["bytes"] for n in seen) / 1e6, 1)}


def prepare(agent, tool):
    """What a scenario does in the container before the agent. Not measured."""


def run_agent(cfg, tool, series, out):
    """One run: every step in the same container and the same session. Returns the results of the steps, None on API error."""
    rid = uuid.uuid4().hex[:8]
    net, gw, agent = (f"{PREFIX}-{x}-{rid}" for x in ("net", "gw", "agent"))
    session = str(uuid.uuid4())
    steps, previous, windows = [], {}, []
    spent = {"seconds": 0.0, "tokens": 0}
    try:
        ip = start_gateway(cfg, gw, net, series == "closed")
        hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
        env = [a for s in SECRETS if os.environ.get(s) for a in ("-e", s)]
        docker("run", "-d", "--init", "--name", agent, "--network", net, *RUN_OPTIONS, *hosts, *env, image(tool), "sleep", "infinity")
        prepare(agent, tool)
        for n, step in enumerate(STEPS, 1):
            d = out / step
            d.mkdir()
            supply(agent, "/work", SCENARIO / "files" / step)
            start = time.time()
            events, seconds, stopped = run_step(
                cfg, ["docker", "exec", agent, *claude_command(cfg, series, prompt_for(cfg, tool, step), session, n == 1)],
                d, spent)
            windows.append((start, start + seconds))
            m = analyse(events, previous)
            if m["agent_error"] or not m["agent_finished"] and not stopped:
                return None
            previous = m["raw_model_usage"]
            spent["seconds"] += seconds
            spent["tokens"] += m["tokens"]["total"]
            app = d / "app"
            docker("cp", f"{agent}:/work/.", str(app))
            tests, acc = test_reports(app), accept(app, d, n)
            add_checks(acc, build_checks(agent, tool, d, n))
            if not tests["reports"]:  # e.g. the agent ran the tests in a copy, or cleaned after them
                tests = rerun_tests(agent, tool, d)
            clean(app, tool)
            ok = acc["accepted"] and tests["tests"] > 0 and not tests["failures"] and not stopped
            outage = None if ok else acc.get("infrastructure") or throttled(events)
            if outage:  # says nothing about the tool: no more tokens are spent, and the run is not counted
                print(f"{step}: {outage} ", end="", flush=True)
                not_counted(out, step, outage)
                return None
            steps.append({"step": step, "success": ok, "seconds": round(seconds, 1), "stopped_by_limit": stopped,
                          "tests": tests, "acceptance": acc, **m})
            print(f"{step} {'ok' if ok else 'FAILED'} ({m['tokens']['total']:,} tokens, {seconds:.0f} s) ", end="", flush=True)
            if stopped:
                break
        time.sleep(2)  # last flush of the gateway
        log = "\n".join(x for x in docker("logs", gw).stdout.splitlines() if x.startswith("{"))
        (out / "network.jsonl").write_text(log + "\n", encoding="utf-8")
        for s, w in zip(steps, windows):
            s.update(downloads(log, *w))
        return steps
    finally:
        docker("rm", "-f", agent, gw, check=False)
        docker("network", "rm", net, check=False)


# In the project directory. The wrapper written by the agent, if any, else the installed tool.
TEST_COMMANDS = {
    "jeka": "if [ -x ./jeka ]; then ./jeka project: test; else jeka project: test; fi",
    "maven": "if [ -x ./mvnw ]; then ./mvnw -B test; else mvn -B test; fi",
    "gradle": "if [ -x ./gradlew ]; then ./gradlew test; else gradle test; fi",
}


def rerun_tests(agent, tool, out):
    """Runs the tests in a copy of the project, in the agent's container, when they left no report. Not measured."""
    copy = "/tmp/bench-tests"
    r = docker("exec", agent, "timeout", "600", "bash", "-c",
               f"rm -rf {copy} && cp -r /work {copy} && cd {copy} && {{ {TEST_COMMANDS[kind(tool)]}; }} 2>&1", check=False)
    (out / "tests-rerun.txt").write_text(redact(r.stdout[-20000:]), encoding="utf-8")
    reports = out / "tests-rerun"
    docker("cp", f"{agent}:{copy}/.", str(reports), check=False)
    tests = {**test_reports(reports), "rerun": True}
    shutil.rmtree(reports, ignore_errors=True)
    docker("exec", agent, "rm", "-rf", copy, check=False)
    return tests


def supply(box, target, source):
    """Copies the content of a directory into a container, as its user. Does nothing when there is no such directory."""
    names = sorted(p.name for p in source.iterdir()) if source.is_dir() else []
    if names:
        tar = subprocess.run(["tar", "c", "-C", str(source), *names], check=True, stdout=subprocess.PIPE).stdout
        subprocess.run(["docker", "exec", "-i", box, "bash", "-c", f"mkdir -p {target} && tar x --no-same-owner -C {target}"],
                       input=tar, check=True)


# Without the tests: those of the agent may rightly expect the genres of the original file.
PACK_COMMANDS = {
    "jeka": "if [ -x ./jeka ]; then ./jeka project: pack; else jeka project: pack; fi",
    "maven": "if [ -x ./mvnw ]; then ./mvnw -B -DskipTests package; else mvn -B -DskipTests package; fi",
    "gradle": "if [ -x ./gradlew ]; then ./gradlew assemble; else gradle assemble; fi",
}


def genre_variants():
    """Changes made to genres.json: name, content, whether the build must succeed."""
    genres = json.loads((ROOT / "scenario/files/7-codegen/catalog/genres.json").read_text(encoding="utf-8"))
    travel = {"code": "TRAVEL", "label": "Travel", "shelf": 9}
    return [("a genre added to the file is built in", genres + [travel], True),
            ("a shelf out of range fails the build", genres + [{**travel, "shelf": 41}], False),
            ("a restricted genre without age fails the build", genres + [{**travel, "restricted": True}], False)]


def build_checks(agent, tool, out, step):
    """Builds a copy of the project with other inputs, in the agent's container. Not measured."""
    if step < 7:
        return []
    copy, checks, logs = "/tmp/bench-build", [], []

    def build(name, setup, env=()):
        r = docker("exec", "-i", *env, agent, "timeout", "600", "bash", "-c",
                   f"rm -rf {copy} && cp -r /work {copy} && cd {copy} && rm -rf {' '.join(BUILD_OUTPUT[kind(tool)])} && {setup} "
                   f"&& touch /tmp/bench-ready && {{ {PACK_COMMANDS[kind(tool)]}; }} 2>&1", check=False)
        ready = docker("exec", agent, "rm", "/tmp/bench-ready", check=False).returncode == 0
        logs.append(f"===== {name}: exit code {r.returncode}\n{r.stdout[-6000:]}")
        return ready, r.returncode, r.stdout[-300:]

    for name, genres, valid in genre_variants():
        text = base64.b64encode(json.dumps(genres, indent=2).encode()).decode()
        ready, code, end = build(name, f"echo {text} | base64 -d > catalog/genres.json")
        ok = ready and (code == 0) == valid and code != 124
        if ok and valid:
            built = pathlib.Path(tempfile.mkdtemp())
            docker("cp", f"{agent}:{copy}/.", str(built), check=False)
            ok = any(b"TRAVEL" in c for jar in runnable_jars(built)[:1] for c in acceptance.genre_classes(jar))
            end = "TRAVEL is not in the Genre class of the jar"
            shutil.rmtree(built, ignore_errors=True)
        checks.append({"name": name, "ok": ok, "detail": "" if ok else f"exit code {code}: {end}"})
    if step >= 8:
        name = "a wrong password fails the build"
        ready, code, end = build(name, "true", ("-e", "SIGNING_PASSWORD=wrong"))
        ok = ready and code not in (0, 124)
        checks.append({"name": name, "ok": ok, "detail": "" if ok else f"exit code {code}: {end}"})
    docker("exec", agent, "rm", "-rf", copy, check=False)
    (out / "build-checks.txt").write_text(redact("\n".join(logs)), encoding="utf-8")
    return checks


def add_checks(acc, checks):
    acc["checks"] += checks
    acc["accepted"] = acc["accepted"] and all(c["ok"] for c in checks)


def total(steps):
    """Metrics of a run: the sum of its steps."""
    add = lambda k: sum(s[k] or 0 for s in steps)
    reads = collections.Counter()
    for s in steps:
        reads.update(s["read_tokens_estimate"])
    return {
        "success": len(steps) == len(STEPS) and all(s["success"] for s in steps),
        "stopped_by_limit": steps[-1]["stopped_by_limit"],
        "tokens": {k: sum(s["tokens"][k] or 0 for s in steps) for k in steps[0]["tokens"]},
        **{k: round(add(k), 4) for k in ("seconds", "build_seconds", "download_seconds", "download_mb", "cost_usd", "turns",
                                         "tool_calls", "builds", "failed_builds")},
        "read_tokens_estimate": dict(reads),
        "web_commands": [c for s in steps for c in s["web_commands"]],
    }


# ---------------------------------------------------------------- smoke test

GRADLE_BUILD = """
buildscript {
  repositories { mavenCentral() }
  dependencies {
    classpath 'com.networknt:json-schema-validator:1.5.6'
    classpath 'org.bouncycastle:bcpkix-jdk18on:1.80'
  }
}
plugins { id 'java'; id 'org.springframework.boot' version '4.2.1'; id 'io.spring.dependency-management' version '1.1.7' }
repositories { mavenCentral() }
dependencies {
  implementation 'org.springframework.boot:spring-boot-starter-web'
  implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
  implementation 'org.springframework.boot:spring-boot-starter-validation'
  implementation 'org.apache.commons:commons-csv:1.12.0'
  implementation 'org.mapstruct:mapstruct:1.6.3'
  annotationProcessor 'org.mapstruct:mapstruct-processor:1.6.3'
  runtimeOnly 'com.h2database:h2'
  testImplementation 'org.springframework.boot:spring-boot-starter-test'
  testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
test { useJUnitPlatform() }
def icons = tasks.register('icons') {
  def dir = layout.buildDirectory.dir('icons')
  outputs.dir dir
  doLast {
    def zip = new File(temporaryDir, 'icons.zip')
    zip.bytes = new URI('https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip').toURL().bytes
    def sha = java.security.MessageDigest.getInstance('SHA-256').digest(zip.bytes).encodeHex().toString()
    if (sha != '100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f') throw new GradleException('Bad checksum ' + sha)
    def out = new File(dir.get().asFile, 'static/icons')
    out.mkdirs()
    def names = []
    new java.util.zip.ZipFile(zip).withCloseable { z ->
      z.entries().each { e ->
        def name = e.name.tokenize('/').last()
        if (name ==~ /book.*[.]svg/) { names << name; new File(out, name).bytes = z.getInputStream(e).bytes }
      }
    }
    new File(out, 'index.json').text = groovy.json.JsonOutput.toJson(names.sort())
  }
}
sourceSets.main.resources.srcDir icons
def script = { name, vars ->
  new GroovyShell(buildscript.classLoader, new Binding(vars + [projectDir: projectDir])).evaluate(file("tools/$name"))
}
def genres = tasks.register('genres') {
  def dir = layout.buildDirectory.dir('genres')
  inputs.dir 'catalog'
  outputs.dir dir
  doLast { script('genres.groovy', [outDir: dir.get().asFile.path]) }
}
sourceSets.main.java.srcDir genres
bootJar.doLast { script('sign.groovy', [jarPath: archiveFile.get().asFile.path]) }
bootJar.outputs.upToDateWhen { false }
"""
SMOKE = {
    "maven": "mvn -B -q package",
    "gradle": f"rm pom.xml && cat > build.gradle <<'EOF'{GRADLE_BUILD}EOF\n"
              "echo \"rootProject.name = 'app'\" > settings.gradle && gradle -q wrapper && ./gradlew -q build",
    # The reference application, in a project scaffolded by JeKa, whose version is checked
    "jeka": "mkdir /tmp/ref && mv pom.xml src tools /tmp/ref && jeka -cp=dev.jeka:springboot-plugin springboot: project: scaffold && "
            "sed -i 's/^jeka.java.version=.*/jeka.java.version=21/' jeka.properties && rm -rf src jeka-src && "
            "mv /tmp/ref/src . && cp -r /tmp/ref-jeka/. . && jeka project: test pack",
}
# Spring Boot 4 needs Gradle 8.14 or later
SMOKE["gradle8"] = SMOKE["gradle"].replace("version '4.2.1'", "version '3.5.0'")


def smoke(cfg, tools=None):
    """A real build per tool, through the closed network: shows that the allowlist is enough, and that it closes."""
    failed = []
    for tool in tools or cfg["tools"]:
        rid = uuid.uuid4().hex[:8]
        net, gw, box = (f"{PREFIX}-{x}-{rid}" for x in ("net", "gw", "box"))
        out = pathlib.Path(tempfile.mkdtemp())
        problems = []
        try:
            ip = start_gateway(cfg, gw, net, True)
            hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
            script = "set -e; if curl -s -m 5 -o /dev/null https://jeka.dev; then echo The web is not closed; exit 9; fi; claude --version\n" + \
                ("jeka --help | grep -e --llms; jeka --llms | grep '^# JeKa'\n" if cfg["tools"][tool].get("ref") else "") + SMOKE[tool]
            docker("run", "-d", "--init", "--name", box, "--network", net, *hosts, image(tool), "sleep", "infinity")
            supply(box, "/work", ROOT / "tests/reference-app")
            supply(box, "/tmp/ref-jeka", ROOT / "tests/reference-jeka")
            for step in STEPS:
                supply(box, "/work", ROOT / "scenario/files" / step)
            r = subprocess.run(["docker", "exec", box, "bash", "-c", script], stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            if r.returncode:
                problems.append("build failed:\n" + r.stdout.decode("utf-8", "replace")[-5000:])
            app = out / "app"
            docker("cp", f"{box}:/work/.", str(app))
            time.sleep(2)
            log = docker("logs", gw).stdout
            tests = test_reports(app)
            if not tests["tests"] or tests["failures"]:
                problems.append(f"tests: {tests}")
            moved = other_version(out, cfg["tools"][tool]) if tool in CHECKED_VERSION else None
            if moved:
                problems.append(f"the project uses version {moved}, not {cfg['tools'][tool]['version']}")
            if not runnable_jars(app):
                problems.append("no runnable jar")
            else:
                acc = accept(app, out, len(STEPS))
                add_checks(acc, build_checks(box, tool, out, len(STEPS)))
                if not acc["accepted"]:
                    wrong = [c for c in acc["checks"] if not c["ok"]]
                    problems.append(f"acceptance: {acc['reason']} {wrong}")
                print(f"{tool}: {len(acc['checks'])} checks", flush=True)
            if '"bytes"' not in log:
                problems.append("no traffic seen by the gateway")
            refused = sorted({x["refused"] or "?" for x in map(json.loads, log.splitlines()) if "refused" in x})
            print(f"{tool}: {'FAILED' if problems else 'ok'}" + (f", refused hosts: {refused}" if refused else ""), flush=True)
            for x in problems:
                print("  " + x, flush=True)
            if problems:
                failed.append(tool)
        finally:
            docker("rm", "-f", box, gw, check=False)
            docker("network", "rm", net, check=False)
            shutil.rmtree(out, ignore_errors=True)
    if failed:
        sys.exit("Smoke test failed: " + ", ".join(failed))


# ---------------------------------------------------------------- evaluation of the application

def runnable_jars(app):
    """Runnable jars with the classes of a Spring Boot application, most recent first."""
    found = []
    for path in app.rglob("*.jar"):
        if path.is_symlink() or not path.is_file():
            continue
        try:
            with zipfile.ZipFile(path) as z:
                names = z.namelist()
                manifest = z.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
        except (zipfile.BadZipFile, KeyError, OSError):
            continue
        spring = any(n.startswith("BOOT-INF/classes/") or n.startswith("org/springframework/boot/") for n in names)
        if "Main-Class:" in manifest and spring:
            found.append(path)
    return sorted(found, key=lambda p: p.stat().st_mtime, reverse=True)


def test_reports(app):
    """Totals of the JUnit XML reports left by the last build, whatever the tool."""
    totals = {"tests": 0, "failures": 0, "reports": 0}
    for path in app.rglob("*.xml"):
        if not path.name.startswith("TEST-") or path.is_symlink():
            continue
        try:
            root = ET.parse(path).getroot()
        except (ET.ParseError, OSError):
            continue
        for suite in [root] if root.tag == "testsuite" else root.findall("testsuite"):
            totals["reports"] += 1
            totals["tests"] += int(suite.get("tests") or 0)
            totals["failures"] += int(suite.get("failures") or 0) + int(suite.get("errors") or 0)
    return totals


def accept(app, out, step):
    jars = runnable_jars(app)
    if not jars:
        return {"accepted": False, "reason": "no runnable jar", "checks": []}
    name = f"{PREFIX}-eval-{uuid.uuid4().hex[:8]}"
    try:
        docker("create", "--name", name, "-p", "127.0.0.1::8080", image("eval"), "java", "-jar", "/app/app.jar")
        docker("cp", str(jars[0]), f"{name}:/app/app.jar")
        docker("start", name)
        port = docker("port", name, "8080").stdout.split()[0].rsplit(":", 1)[1]
        base = f"http://127.0.0.1:{port}"
        up = False
        for _ in range(120):
            try:
                urllib.request.urlopen(base + "/books", timeout=5)
                up = True
            except urllib.error.HTTPError:
                up = True
            except OSError:
                time.sleep(1)
            if up or docker("inspect", "-f", "{{.State.Running}}", name).stdout.strip() != "true":
                break
        checks = acceptance.run(base, step, jars[0], app) if up else []
        return {"accepted": up and all(c["ok"] for c in checks), "jar": str(jars[0].relative_to(app)),
                "reason": None if up else "the jar did not start", "checks": checks}
    except (RuntimeError, IndexError) as e:
        return {"accepted": False, "jar": str(jars[0].relative_to(app)), "reason": str(e), "checks": []}
    finally:
        log = docker("logs", name, check=False)
        (out / "app-log.txt").write_text(log.stdout + log.stderr, encoding="utf-8")
        docker("rm", "-f", name, check=False)


def clean(app, tool):
    """Keeps the sources written by the agent, not the build output nor a nested Git repository."""
    output = NOT_SOURCES.union(BUILD_OUTPUT[kind(tool)])
    for path in sorted(app.rglob("*")):
        in_sources = path.name != ".git" and "src" in path.relative_to(app).parts[:-1]  # e.g. src/build/java
        if path.is_dir() and not path.is_symlink() and path.name in output and not in_sources:
            shutil.rmtree(path, ignore_errors=True)


# ---------------------------------------------------------------- campaign

def manifest(cfg):
    keys = ("model", "effort", "claude_code_version", "tools", "java_version", "limits", "allowed_hosts", "seed")
    return {**{k: cfg[k] for k in keys}, "steps": {s: prompt_for(cfg, next(iter(cfg["tools"])), s) for s in STEPS},
            "files": {str(p.relative_to(SCENARIO / "files")): hashlib.sha256(p.read_bytes()).hexdigest()
                      for p in sorted((SCENARIO / "files").rglob("*")) if p.is_file()}}


def plan(cfg, runs, series, tools):
    """Runs in random order, by rounds: a campaign stopped early stays balanced between tools and series."""
    rnd = random.Random(cfg["seed"])
    result = []
    for n in range(1, runs + 1):
        batch = [(s, t, n) for s in SERIES for t in sorted(cfg["tools"])]
        rnd.shuffle(batch)
        result += [b for b in batch if b[0] in series and b[1] in tools]
    return result


def print_plan(cfg, args):
    """JSON matrix of the runs that are missing in the campaign, for GitHub Actions."""
    camp = RESULTS / args.campaign
    todo = plan(cfg, args.runs or cfg["runs"], args.series, args.tools or list(cfg["tools"]))
    print(json.dumps([{"series": s, "tool": t, "number": n} for s, t, n in todo
                      if not (camp / s / t / f"run-{n}" / "result.json").exists()]))


def check_repository(url="https://repo.maven.apache.org/maven2/junit/junit/4.13.2/junit-4.13.2.pom", minutes=15):
    """Waits for Maven Central to serve this machine, before spending tokens: shared runners may be refused (HTTP 429)."""
    end = time.time() + minutes * 60
    while True:
        try:
            with urllib.request.urlopen(url, timeout=20):
                return
        except OSError as e:  # HTTPError included
            if time.time() > end:
                sys.exit(f"Maven Central doesn't serve this machine: {e}. Nothing was run: try again later, or elsewhere.")
            time.sleep(60)


def not_counted(out, step, reason):
    """Tells in the report that a run was dropped, and why: dropping failures silently would flatter a tool."""
    entry = {"tool": out.parent.name, "run": out.name, "step": step, "reason": reason,
             "date": datetime.datetime.now().astimezone().isoformat(timespec="seconds")}
    name = f"not-counted-{out.name}-{uuid.uuid4().hex[:6]}.json"
    (out.parent / name).write_text(json.dumps(entry, indent=2), encoding="utf-8")


def run(cfg, args):
    if not any(os.environ.get(s) for s in SECRETS):
        sys.exit("Set ANTHROPIC_API_KEY or CLAUDE_CODE_OAUTH_TOKEN (from `claude setup-token`).")
    camp = RESULTS / args.campaign
    camp.mkdir(parents=True, exist_ok=True)
    mf = camp / "campaign.json"
    current = json.loads(json.dumps(manifest(cfg)))
    if mf.exists():
        if json.loads(mf.read_text(encoding="utf-8"))["manifest"] != current:
            sys.exit("The model, versions, limits or prompt differ from this campaign: use another --campaign name.")
    else:
        mf.write_text(json.dumps({"started": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
                                  "manifest": current}, indent=2, ensure_ascii=False), encoding="utf-8")
    todo = plan(cfg, args.runs or cfg["runs"], args.series, args.tools or list(cfg["tools"]))
    if args.number:
        todo = [t for t in plan(cfg, args.number, args.series, args.tools or list(cfg["tools"])) if t[2] == args.number]
    api_errors = 0
    for i, (series, tool, n) in enumerate(todo, 1):
        out = camp / series / tool / f"run-{n}"
        if (out / "result.json").exists():
            continue
        shutil.rmtree(out, ignore_errors=True)
        out.mkdir(parents=True)
        print(f"[{i}/{len(todo)}] {series} {tool} run {n} ... ", end="", flush=True)
        check_repository()
        steps = run_agent(cfg, tool, series, out)
        if steps is None:
            # API or sign-in failure: says nothing about the tool. Not recorded, so a restart runs it again.
            api_errors += 1
            print(f"agent error or outage, not recorded (see {out})")
            if api_errors == 2:
                sys.exit("Two agent errors or outages: stopping. Fix the cause and run the same command again.")
            continue
        res = {"tool": tool, "series": series, "run": n,
               "date": datetime.datetime.now().astimezone().isoformat(timespec="seconds"), **total(steps), "steps": steps}
        (out / "result.json").write_text(json.dumps(res, indent=2, ensure_ascii=False), encoding="utf-8")
        print(f"=> {'success' if res['success'] else 'FAILED'}, {res['tokens']['total']:,} tokens, {res['seconds']:.0f} s")
    report(cfg, args)
    if api_errors:
        sys.exit("Some runs are missing: run the same command again.")


# ---------------------------------------------------------------- report

METRICS = [
    ("Total tokens", lambda r: r["tokens"]["total"], "{:,.0f}"),
    ("Input tokens, not cached", lambda r: r["tokens"]["input"], "{:,.0f}"),
    ("Cache write tokens", lambda r: r["tokens"]["cache_write"], "{:,.0f}"),
    ("Cache read tokens", lambda r: r["tokens"]["cache_read"], "{:,.0f}"),
    ("Output tokens, thinking included", lambda r: r["tokens"]["output"], "{:,.0f}"),
    ("Thinking tokens", lambda r: r["tokens"]["thinking"], "{:,.0f}"),
    ("Time, end to end (s)", lambda r: r["seconds"], "{:,.0f}"),
    ("of which build commands (s)", lambda r: r["build_seconds"], "{:,.0f}"),
    ("of which downloading (s)", lambda r: r["download_seconds"], "{:,.0f}"),
    ("Cost at API prices (USD)", lambda r: r["cost_usd"], "{:,.2f}"),
    ("Turns", lambda r: r["turns"], "{:,.0f}"),
    ("Tool calls", lambda r: r["tool_calls"], "{:,.0f}"),
    ("Builds", lambda r: r["builds"], "{:,.0f}"),
    ("Failed builds", lambda r: r["failed_builds"], "{:,.0f}"),
    ("Read from build output (tokens, estimate)", lambda r: r["read_tokens_estimate"].get("build", 0), "{:,.0f}"),
    ("Read from tool help (tokens, estimate)", lambda r: r["read_tokens_estimate"].get("help", 0), "{:,.0f}"),
    ("Read from the web (tokens, estimate)", lambda r: r["read_tokens_estimate"].get("web", 0), "{:,.0f}"),
]


def cell(rows, get, fmt):
    v = [x for x in map(get, rows) if x is not None]
    if not v:
        return "n/a"
    return f"{fmt.format(statistics.median(v))} ({fmt.format(min(v))} – {fmt.format(max(v))})"


CHECKED_VERSION = ("jeka", "gradle8")


def other_version(run_dir, tool):
    """The version of the tool the agent switched its project to, if it is not the one measured, else None."""
    for f in sorted(run_dir.rglob("gradle-wrapper.properties")):
        found = re.search(r"gradle-([\w.-]+?)-(?:bin|all)\.zip", f.read_text(encoding="utf-8", errors="replace"))
        if found and found[1] != tool["version"]:
            return found[1]
    for f in sorted([*run_dir.glob("app/jeka.properties"), *run_dir.glob("*/app/jeka.properties")]):
        found = re.search(r"^\s*jeka\.version\s*[=:]\s*(\S+)", f.read_text(encoding="utf-8", errors="replace"), re.M)
        if found and found[1] not in (tool["version"], "."):
            return found[1]
    return None


RECLASSIFIED = ("builds", "failed_builds", "build_seconds", "read_tokens_estimate")


def reclassify(args):
    """Counts again the builds, and what the agent read, of a recorded campaign: after a change of `classify`."""
    for f in sorted((RESULTS / args.campaign).glob("*/*/run-*/result.json")):
        r = json.loads(f.read_text(encoding="utf-8"))
        before = json.dumps(r)
        for s in r["steps"]:
            lines = (f.parent / s["step"] / "transcript.jsonl").read_text(encoding="utf-8").split("\n")
            events = [e for e in map(json.loads, filter(None, lines)) if isinstance(e.get("message", {}), dict)]
            m = analyse(events)
            s.update({k: m[k] for k in RECLASSIFIED})
        r.update({k: total(r["steps"])[k] for k in RECLASSIFIED})
        if json.dumps(r) != before:
            f.write_text(json.dumps(r, indent=2, ensure_ascii=False), encoding="utf-8")
            print("updated", f.relative_to(RESULTS))


def report(cfg, args):
    camp = RESULTS / args.campaign
    info = json.loads((camp / "campaign.json").read_text(encoding="utf-8"))
    m = info["manifest"]
    rows = [json.loads(p.read_text(encoding="utf-8")) for p in sorted(camp.glob("*/*/run-*/result.json"))]
    tools = list(m["tools"])
    for r in rows:
        r["other_version"] = other_version(camp / r["series"] / r["tool"] / f"run-{r['run']}", m["tools"][r["tool"]]) \
            if r["tool"] in CHECKED_VERSION else None
    md = [f"# Campaign {args.campaign}", "",
          f"- Model: `{m['model']}`, effort `{m['effort']}`; Claude Code {m['claude_code_version']}",
          "- Tools: " + ", ".join(f"{t['label']} {t['version']}" + (f" ({'snapshot of' if t.get('snapshot') else 'built from'} commit {t['ref'][:8]})" if t.get("ref") else "") for t in m["tools"].values()) + f"; Java {m['java_version']}",
          f"- Runs from {min((r['date'] for r in rows), default='-')} to {max((r['date'] for r in rows), default='-')}",
          f"- Limit per run: {m['limits']['minutes']} min, {m['limits']['tokens']:,} tokens", "",
          "One run is one session: " + ", then ".join(m["steps"]) + ". ",
          "Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and "
          "the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on "
          "its easiest ones."]
    for s in SERIES:
        sub = {t: [r for r in rows if r["series"] == s and r["tool"] == t] for t in tools}
        if not any(sub.values()):
            continue
        # Dropped when they ran, or found afterward by reading them
        dropped = [json.loads(p.read_text(encoding="utf-8")) for p in sorted((camp / s).glob("*/not-counted-*.json"))]
        dropped += [{"tool": t, "run": f"run-{r['run']}", **r["infrastructure"], "tokens": r["tokens"]["total"]} for t in tools for r in sub[t] if r.get("infrastructure")]
        sub = {t: [r for r in sub[t] if not r.get("infrastructure")] for t in tools}
        good = {t: [r for r in sub[t] if r["success"] and not r["other_version"]] for t in tools}
        md += ["", f"## Web {s}", "", "| | " + " | ".join(m["tools"][t]["label"] for t in tools) + " |",
               "|---|" + "---:|" * len(tools),
               "| Successful runs | " + " | ".join(f"{sum(r['success'] for r in sub[t])} / {len(sub[t])}" for t in tools) + " |",
               "| Stopped by the limit | " + " | ".join(str(sum(bool(r["stopped_by_limit"]) for r in sub[t])) for t in tools) + " |"]
        for label, get, fmt in METRICS:
            md.append(f"| {label} | " + " | ".join(cell(good[t], get, fmt) for t in tools) + " |")
        names = list(m["steps"])
        md += ["", "Cumulated after each step: does the learning cost of a tool pay off along the way?", "",
               "| After step | " + " | ".join(m["tools"][t]["label"] for t in tools) + " |", "|---|" + "---:|" * len(tools)]
        for i, name in enumerate(names, 1):
            cells = []
            for t in tools:
                cum = [(sum(x["cost_usd"] or 0 for x in r["steps"][:i]), sum(x["tokens"]["total"] for x in r["steps"][:i]),
                        sum(x["seconds"] for x in r["steps"][:i])) for r in good[t]]
                cells.append("${:,.2f}, {:,.0f} tokens, {:,.0f} s".format(*map(statistics.median, zip(*cum))) if cum else "n/a")
            md.append(f"| {name} | " + " | ".join(cells) + " |")
        md += ["", "Each step alone:", "",
               "| Step | " + " | ".join(m["tools"][t]["label"] for t in tools) + " |", "|---|" + "---:|" * len(tools)]
        for i, name in enumerate(names):
            cells = []
            for t in tools:
                v = [(r["steps"][i]["cost_usd"] or 0, r["steps"][i]["tokens"]["total"], r["steps"][i]["seconds"],
                      r["steps"][i]["builds"], r["steps"][i]["failed_builds"]) for r in good[t]]
                cells.append("${:,.2f}, {:,.0f} tokens, {:,.0f} s, {:,.0f} builds, {:,.0f} failed".format(
                    *map(statistics.median, zip(*v))) if v else "n/a")
            md.append(f"| {name} | " + " | ".join(cells) + " |")
        moved = [r for t in tools for r in sub[t] if r["other_version"]]
        if moved:
            md += ["", "Runs left out of the figures above: the agent switched its project to another version of the tool:", ""]
            md += [f"- {r['tool']} run {r['run']}: {r['other_version']}" for r in moved]
        if dropped:
            md += ["", "Runs not counted, neither as successes nor as failures: an outage outside the tool made them fail:", ""]
            md += [f"- {d['tool']} {d['run']}, step {d['step']}: {d['reason']}"
                   + (f" ({d['tokens']:,} tokens in all)" if d.get("tokens") else "") for d in dropped]
        failed = [r for t in tools for r in sub[t] if not r["success"]]
        if failed:
            md += ["", "Failed runs:", ""]
            for r in failed:
                x = next(x for x in r["steps"] if not x["success"])
                why = f"stopped by the {x['stopped_by_limit']} limit" if x["stopped_by_limit"] else \
                    x["acceptance"]["reason"] or \
                    ", ".join(c["name"] for c in x["acceptance"]["checks"] if not c["ok"]) or \
                    f"tests: {x['tests']['tests']} run, {x['tests']['failures']} failed"
                md.append(f"- {r['tool']} run {r['run']}, step {x['step']}: {why}")
        leaks = [r for t in tools for r in sub[t] if r["web_commands"]] if s == "closed" else []
        if leaks:
            md += ["", "Runs to check by hand: a shell command names an outside URL, on a host that builds need:", ""]
            md += [f"- {r['tool']} run {r['run']}: `{r['web_commands'][0].splitlines()[0]}`" for r in leaks]
    (camp / "report.md").write_text("\n".join(md) + "\n", encoding="utf-8")
    with open(camp / "runs.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["series", "tool", "run", "date", "success", "stopped_by_limit", "other_version", "infrastructure", *[x[0] for x in METRICS]])
        for r in rows:
            w.writerow([r["series"], r["tool"], r["run"], r["date"], r["success"], r["stopped_by_limit"] or "",
                        r["other_version"] or "", (r.get("infrastructure") or {}).get("reason", ""), *[get(r) for _, get, _ in METRICS]])
    print(f"{len(rows)} runs: {camp / 'report.md'}")


# ---------------------------------------------------------------- build times

# Each command starts with the launcher of the project ($B). "ci": in a new JVM, as on a build server.
BUILD_TIMES = {
    "ci": ("Clean build with tests, no daemon", {
        "jeka": "$B project: test pack --clean", "maven": "$B -B clean package", "gradle": "$B --no-daemon clean build"}),
    "clean": ("Clean build with tests", {
        "jeka": "$B project: test pack --clean", "maven": "$B -B clean package", "gradle": "$B clean build"}),
    "clean-jar": ("Clean build, jar only", {
        "jeka": "$B project: pack --clean", "maven": "$B -B -DskipTests clean package", "gradle": "$B clean assemble"}),
    "changed": ("One class added, jar only", {
        "jeka": "$B project: pack", "maven": "$B -B -DskipTests package", "gradle": "$B assemble"}),
    "unchanged": ("Nothing changed, jar only", {
        "jeka": "$B project: pack", "maven": "$B -B -DskipTests package", "gradle": "$B assemble"}),
    "unchanged-tests": ("Nothing changed, with tests", {
        "jeka": "$B project: test pack", "maven": "$B -B package", "gradle": "$B build"}),
}
LAUNCHERS = {"jeka": ("./jeka", "jeka"), "maven": ("./mvnw", "mvn"), "gradle": ("./gradlew", "gradle")}


def time_builds(cfg, tool, app, repeat):
    """Median seconds of each build of BUILD_TIMES on a project written by an agent, dependencies already downloaded."""
    rid = uuid.uuid4().hex[:8]
    net, gw, box = (f"{PREFIX}-{x}-{rid}" for x in ("net", "gw", "box"))
    wrapper, installed = LAUNCHERS[kind(tool)]

    def build(command, before="true"):
        script = (f"cd /work && B={installed}; [ -x {wrapper} ] && B={wrapper}; {before}; s=$(date +%s%N); "
                  f"timeout 900 {command} > /tmp/build.log 2>&1; r=$?; e=$(date +%s%N); "
                  "[ $r = 0 ] || tail -c 3000 /tmp/build.log; echo; echo $r $(((e - s) / 1000000))")
        lines = docker("exec", box, "bash", "-c", script).stdout.strip().splitlines()
        code, ms = map(int, lines[-1].split())
        if code:
            raise RuntimeError(f"{command}: exit code {code}\n" + "\n".join(lines[:-1]))
        return ms / 1000

    try:
        ip = start_gateway(cfg, gw, net, True)
        hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
        docker("run", "-d", "--init", "--name", box, "--network", net, *hosts, image(tool), "sleep", "infinity")
        supply(box, "/work", app)
        for name in ("clean", "clean-jar"):  # not measured: downloads, and starts the daemon of Gradle
            build(BUILD_TIMES[name][1][kind(tool)])
        times = {}
        for name, (_, commands) in BUILD_TIMES.items():
            if name == "ci" and kind(tool) != "gradle":
                continue  # same as "clean"
            values = []
            for i in range(repeat):
                before = "true"
                if name == "changed":
                    before = ("f=$(find src/main/java -name '*.java' ! -name '*-info.java' | sort | head -1); "
                              f"sed \"/^package /!d\" $f > ${{f%/*}}/Added{i}.java; echo \"class Added{i} {{}}\" >> ${{f%/*}}/Added{i}.java")
                values.append(build(commands[kind(tool)], before))
            times[name] = values
        times.setdefault("ci", times["clean"])
        return times
    finally:
        docker("rm", "-f", box, gw, check=False)
        docker("network", "rm", net, check=False)


def build_times(cfg, args):
    """Builds again the projects of a campaign, before the custom build steps and at the end. No agent."""
    camp = RESULTS / args.campaign
    rows = []
    for f in sorted(camp.glob("*/*/run-*/result.json")):
        r = json.loads(f.read_text(encoding="utf-8"))
        if not r["success"] or args.tools and r["tool"] not in args.tools:
            continue
        for step in ("5-concurrency", "8-signature"):
            app = f.parent / step / "app"
            row = {k: r[k] for k in ("series", "tool", "run")} | {"step": step}
            try:
                row["times"] = time_builds(cfg, r["tool"], app, args.repeat)
            except RuntimeError as e:
                row["error"] = str(e)[-3000:]
            row["tests"] = next(s["tests"]["tests"] for s in r["steps"] if s["step"] == step)
            rows.append(row)
            print(json.dumps(row), flush=True)
    if not rows:
        sys.exit("No successful run to build.")
    (camp / "build-times.json").write_text(json.dumps(rows, indent=2), encoding="utf-8")
    tools = [t for t in cfg["tools"] if any(r["tool"] == t for r in rows)]
    md = [f"# Build times of the projects of campaign {args.campaign}", "",
          "Seconds, measured on one machine without any agent, dependencies already downloaded: median of the runs, each being "
          f"the median of {args.repeat} builds. The number of tests is that of the agent: compare the builds with tests with care. "
          "Gradle keeps its daemon between builds, except on the first line."]
    for step, title in (("5-concurrency", "Before the custom build steps"), ("8-signature", "At the end, with the three custom tasks")):
        md += ["", f"## {title}", "", "| Build | " + " | ".join(cfg["tools"][t]["label"] for t in tools) + " |",
               "|---|" + "---:|" * len(tools)]
        good = {t: [r for r in rows if r["tool"] == t and r["step"] == step and "times" in r] for t in tools}
        for name, (label, _) in BUILD_TIMES.items():
            md.append(f"| {label} | " + " | ".join(
                f"{statistics.median(statistics.median(r['times'][name]) for r in good[t]):.1f}" if good[t] else "n/a" for t in tools) + " |")
        md.append("| Tests in the project | " + " | ".join(
            f"{statistics.median(r['tests'] for r in good[t]):.0f}" if good[t] else "n/a" for t in tools) + " |")
    failed = [r for r in rows if "error" in r]
    if failed:
        md += ["", "Not measured, the build failed:", ""] + [f"- {r['tool']} run {r['run']}, {r['step']}" for r in failed]
    (camp / "build-times.md").write_text("\n".join(md) + "\n", encoding="utf-8")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--config", default=str(ROOT / "config.json"))
    ap.add_argument("--jeka-snapshot", action="store_true",
                    help="JeKa snapshot published on Maven Central, checked against the commit of config.json (jeka_snapshot)")
    ap.add_argument("--jeka-source", action="store_true",
                    help="JeKa built from the commit of config.json (jeka_source), instead of the released version")
    ap.add_argument("--gradle8", action="store_true", help="also an old version of Gradle (gradle8 in config.json)")
    ap.add_argument("--model", help="model of the agent, instead of the one of config.json")
    ap.add_argument("--effort", help="effort of the agent, instead of the one of config.json")
    sub = ap.add_subparsers(dest="cmd", required=True)
    for name in ("build", "smoke"):
        sub.add_parser(name).add_argument("--tools", nargs="+", choices=TOOLS)
    for name in ("run", "plan", "report", "reclassify"):
        p = sub.add_parser(name)
        p.add_argument("--campaign", required=True)
        if name == "run":
            p.add_argument("--number", type=int, help="only this run number")
        if name not in ("report", "reclassify"):
            p.add_argument("--runs", type=int, help="runs per tool and per series (default: config.json)")
            p.add_argument("--series", nargs="+", choices=SERIES, default=list(SERIES))
            p.add_argument("--tools", nargs="+", choices=TOOLS)
    p = sub.add_parser("build-times", help="builds again the projects of a campaign and measures it, without agent")
    p.add_argument("--campaign", required=True)
    p.add_argument("--tools", nargs="+", choices=TOOLS)
    p.add_argument("--repeat", type=int, default=3)
    args = ap.parse_args()
    if not re.match(r"^[\w.-]+$", getattr(args, "campaign", "x")):
        sys.exit("Campaign name: letters, digits, '.', '_' and '-' only.")
    cfg = json.loads(pathlib.Path(args.config).read_text(encoding="utf-8"))
    cfg["model"] = args.model or cfg["model"]
    cfg["effort"] = args.effort or cfg["effort"]
    if args.gradle8:
        cfg["tools"]["gradle8"] = cfg["gradle8"]
    if args.jeka_source:
        cfg["tools"]["jeka"] = cfg["jeka_source"]
    if args.jeka_snapshot:
        cfg["tools"]["jeka"] = cfg["jeka_snapshot"]
        cfg["allowed_hosts"] = cfg["allowed_hosts"] + ["central.sonatype.com"]
    {"build": lambda: build(cfg, args.tools), "smoke": lambda: smoke(cfg, args.tools), "plan": lambda: print_plan(cfg, args), "run": lambda: run(cfg, args), "report": lambda: report(cfg, args),
     "reclassify": lambda: reclassify(args),
     "build-times": lambda: build_times(cfg, args)}[args.cmd]()


if __name__ == "__main__":
    main()
