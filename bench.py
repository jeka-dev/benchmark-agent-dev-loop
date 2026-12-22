#!/usr/bin/env python3
"""End-to-end benchmark: a naive AI agent builds the same application with JeKa, Maven and Gradle.

  bench.py build                     build the Docker images
  bench.py smoke                     check the images and the closed network with real builds, without any agent
  bench.py run    --campaign NAME    run what is missing in the campaign (safe to stop and restart)
  bench.py report --campaign NAME    write report.md and runs.csv

Needs Docker and Python 3.9+, and ANTHROPIC_API_KEY or CLAUDE_CODE_OAUTH_TOKEN in the environment.
"""
import argparse
import collections
import csv
import datetime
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
BUILD_OUTPUT = {".git", "target", "build", "jeka-output", ".gradle", ".jeka-work"}
PREFIX = "agentbench"


def docker(*args, check=True, **kw):
    r = subprocess.run(["docker", *args], capture_output=True, text=True, **kw)
    if check and r.returncode:
        raise RuntimeError(f"docker {' '.join(args[:2])}: {r.stderr.strip()}")
    return r


# ---------------------------------------------------------------- images

def image(tool):
    return f"{PREFIX}-{tool}"


def build(cfg, tools=None):
    common = ["--build-arg", f"JAVA_VERSION={cfg['java_version']}",
              "--build-arg", f"CLAUDE_CODE_VERSION={cfg['claude_code_version']}", "-f", str(ROOT / "docker/Dockerfile")]
    for target in [*(tools or cfg["tools"]), "eval", "gateway"]:
        version = cfg["tools"].get(target, {}).get("version")
        extra = ["--build-arg", f"TOOL_VERSION={version}"] if version else []
        print(f"== image {target}", flush=True)
        subprocess.run(["docker", "build", "--target", target, "-t", image(target), *common, *extra,
                        str(ROOT / "gateway")], check=True)


# ---------------------------------------------------------------- commands of the agent

SEGMENT = re.compile(r"&&|\|\||[;\n|]")
TOOL_NAMES = {"mvn": "maven", "mvnw": "maven", "gradle": "gradle", "gradlew": "gradle", "jeka": "jeka"}
FAILURE = re.compile(r"BUILD FAILURE|BUILD FAILED|FAILURE: Build failed")


def classify(command):
    """'build', 'help' (documentation of a build tool), 'web' or 'other', from a shell command."""
    kinds = set()
    for seg in SEGMENT.split(command):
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


def analyse(events):
    """Metrics from the stream-json events of Claude Code, each stamped on arrival with `_t` (seconds)."""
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
    mu = (result or {}).get("modelUsage") or {}
    if mu:
        tokens = {"input": sum(m.get("inputTokens", 0) for m in mu.values()),
                  "cache_write": sum(m.get("cacheCreationInputTokens", 0) for m in mu.values()),
                  "cache_read": sum(m.get("cacheReadInputTokens", 0) for m in mu.values()),
                  "output": sum(m.get("outputTokens", 0) for m in mu.values())}
    else:  # stopped by the limit: no final event, output is a lower bound
        tokens = live_tokens(usage)
    details = ((result or {}).get("usage") or {}).get("output_tokens_details") or {}
    tokens["thinking"] = details.get("thinking_tokens")  # already counted in output
    tokens["total"] = sum(tokens[k] for k in ("input", "cache_write", "cache_read", "output"))
    return {
        "tokens": tokens,
        "tokens_complete": bool(mu),
        "cost_usd": (result or {}).get("total_cost_usd"),
        "turns": (result or {}).get("num_turns") or len(usage),
        "tool_calls": sum(calls.values()), "tool_calls_by_name": dict(calls),
        "builds": builds, "failed_builds": failed_builds, "build_seconds": round(build_seconds, 1),
        "read_tokens_estimate": {k: round(v / 4) for k, v in reads.items()},
        "web_commands": web_commands,
        "models": sorted(models | set(mu)),
        "agent_error": bool((result or {}).get("is_error")),
        "agent_finished": result is not None,
    }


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


def claude_command(cfg, series, prompt):
    cmd = ["claude", "-p", prompt, "--model", cfg["model"], "--effort", cfg["effort"],
           "--output-format", "stream-json", "--verbose", "--dangerously-skip-permissions",
           "--strict-mcp-config", "--disable-slash-commands"]
    if series == "closed":
        cmd += ["--disallowedTools", "WebSearch,WebFetch"]
    return cmd


def prompt_for(cfg, tool):
    contract = (ROOT / "scenario/contract.md").read_text(encoding="utf-8").strip()
    return (ROOT / "scenario/prompt.md").read_text(encoding="utf-8").strip() \
        .replace("{tool}", cfg["tools"][tool]["label"]).replace("{contract}", contract)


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


def run_agent(cfg, tool, series, out):
    rid = uuid.uuid4().hex[:8]
    net, gw, agent = (f"{PREFIX}-{x}-{rid}" for x in ("net", "gw", "agent"))
    stopped = None
    events = []
    try:
        ip = start_gateway(cfg, gw, net, series == "closed")
        hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
        env = [a for s in SECRETS if os.environ.get(s) for a in ("-e", s)]
        cmd = ["docker", "run", "--name", agent, "--network", net, *hosts, *env, image(tool),
               *claude_command(cfg, series, prompt_for(cfg, tool))]
        start = time.time()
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
            usage = {}
            while True:
                try:
                    item = lines.get(timeout=1)
                except queue.Empty:
                    item = ()
                if item is None:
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
                if stopped is None:
                    if time.time() - start > cfg["limits"]["minutes"] * 60:
                        stopped = "time"
                    elif sum(live_tokens(usage).values()) > cfg["limits"]["tokens"]:
                        stopped = "tokens"
                    if stopped:
                        docker("kill", agent, check=False)
            p.wait()
            seconds = time.time() - start
        text = (out / "stderr.txt").read_text(encoding="utf-8")
        (out / "stderr.txt").write_text(redact(text), encoding="utf-8")
        app = out / "app"
        docker("cp", f"{agent}:/work/.", str(app))
        time.sleep(2)  # last flush of the gateway
        log = docker("logs", gw).stdout
        (out / "network.jsonl").write_text(log, encoding="utf-8")
        net_events = [json.loads(x) for x in log.splitlines() if x.startswith("{")]
        downloads = [n for n in net_events if n.get("bytes") and n["host"] != API_HOST]
        metrics = analyse(events)
        metrics.update({
            "seconds": round(seconds, 1), "stopped_by_limit": stopped, "exit_code": p.returncode,
            "download_seconds": len({n["t"] for n in downloads}),
            "download_mb": round(sum(n["bytes"] for n in downloads) / 1e6, 1),
            "refused_hosts": sorted({n["refused"] or "?" for n in net_events if "refused" in n}),
        })
        return metrics, app
    finally:
        docker("rm", "-f", agent, gw, check=False)
        docker("network", "rm", net, check=False)


# ---------------------------------------------------------------- smoke test

GRADLE_BUILD = """
plugins { id 'java'; id 'org.springframework.boot' version '4.2.1'; id 'io.spring.dependency-management' version '1.1.7' }
repositories { mavenCentral() }
dependencies {
  implementation 'org.springframework.boot:spring-boot-starter-web'
  implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
  implementation 'org.springframework.boot:spring-boot-starter-validation'
  runtimeOnly 'com.h2database:h2'
  testImplementation 'org.springframework.boot:spring-boot-starter-test'
  testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
test { useJUnitPlatform() }
"""
SMOKE = {
    "maven": "mvn -B -q package",
    "gradle": f"rm pom.xml && cat > build.gradle <<'EOF'{GRADLE_BUILD}EOF\n"
              "echo \"rootProject.name = 'app'\" > settings.gradle && gradle -q wrapper && ./gradlew -q build",
    "jeka": "rm -rf pom.xml src && jeka -cp=dev.jeka:springboot-plugin springboot: project: scaffold && "
            "sed -i 's/^jeka.java.version=.*/jeka.java.version=21/' jeka.properties && jeka project: test pack",
}


def smoke(cfg):
    """A real build per tool, through the closed network: shows that the allowlist is enough, and that it closes."""
    failed = []
    for tool in cfg["tools"]:
        rid = uuid.uuid4().hex[:8]
        net, gw, box = (f"{PREFIX}-{x}-{rid}" for x in ("net", "gw", "box"))
        out = pathlib.Path(tempfile.mkdtemp())
        problems = []
        try:
            ip = start_gateway(cfg, gw, net, True)
            hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
            script = "set -e; tar x; if curl -s -m 5 -o /dev/null https://jeka.dev; then echo The web is not closed; exit 9; fi; claude --version\n" + SMOKE[tool]
            tar = subprocess.run(["tar", "c", "-C", str(ROOT / "tests/reference-app"), "pom.xml", "src"],
                                 check=True, stdout=subprocess.PIPE).stdout
            r = subprocess.run(["docker", "run", "-i", "--name", box, "--network", net, *hosts, image(tool),
                                "bash", "-c", script], input=tar, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            if r.returncode:
                problems.append("build failed:\n" + r.stdout.decode("utf-8", "replace")[-5000:])
            app = out / "app"
            docker("cp", f"{box}:/work/.", str(app))
            time.sleep(2)
            log = docker("logs", gw).stdout
            tests = test_reports(app)
            if not tests["tests"] or tests["failures"]:
                problems.append(f"tests: {tests}")
            if not runnable_jars(app):
                problems.append("no runnable jar")
            elif tool != "jeka":  # the JeKa sample is another application
                acc = accept(app, out)
                if not acc["accepted"]:
                    problems.append(f"acceptance: {acc}")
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


def accept(app, out):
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
        checks = acceptance.run(base) if up else []
        return {"accepted": up and all(c["ok"] for c in checks), "jar": str(jars[0].relative_to(app)),
                "reason": None if up else "the jar did not start", "checks": checks}
    except (RuntimeError, IndexError) as e:
        return {"accepted": False, "jar": str(jars[0].relative_to(app)), "reason": str(e), "checks": []}
    finally:
        log = docker("logs", name, check=False)
        (out / "app-log.txt").write_text(log.stdout + log.stderr, encoding="utf-8")
        docker("rm", "-f", name, check=False)


def clean(app):
    """Keeps the sources written by the agent, not the build output nor a nested Git repository."""
    for path in sorted(app.rglob("*")):
        if path.is_dir() and not path.is_symlink() and path.name in BUILD_OUTPUT:
            shutil.rmtree(path, ignore_errors=True)


# ---------------------------------------------------------------- campaign

def manifest(cfg):
    keys = ("model", "effort", "claude_code_version", "tools", "java_version", "limits", "allowed_hosts", "seed")
    return {**{k: cfg[k] for k in keys}, "prompts": {t: prompt_for(cfg, t) for t in cfg["tools"]}}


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
    camp = ROOT / "results" / args.campaign
    todo = plan(cfg, args.runs or cfg["runs"], args.series, args.tools or list(cfg["tools"]))
    print(json.dumps([{"series": s, "tool": t, "number": n} for s, t, n in todo
                      if not (camp / s / t / f"run-{n}" / "result.json").exists()]))


def run(cfg, args):
    if not any(os.environ.get(s) for s in SECRETS):
        sys.exit("Set ANTHROPIC_API_KEY or CLAUDE_CODE_OAUTH_TOKEN (from `claude setup-token`).")
    camp = ROOT / "results" / args.campaign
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
        metrics, app = run_agent(cfg, tool, series, out)
        if metrics["agent_error"] or not metrics["agent_finished"] and not metrics["stopped_by_limit"]:
            # API or sign-in failure: says nothing about the tool. Not recorded, so a restart runs it again.
            api_errors += 1
            print(f"agent error, not recorded (see {out / 'transcript.jsonl'})")
            if api_errors == 2:
                sys.exit("Two agent errors: stopping. Fix the cause and run the same command again.")
            continue
        tests = test_reports(app)
        acc = accept(app, out)
        ok = acc["accepted"] and tests["tests"] > 0 and not tests["failures"] and not metrics["stopped_by_limit"]
        res = {"tool": tool, "series": series, "run": n,
               "date": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
               "success": ok, "tests": tests, "acceptance": acc, **metrics}
        clean(app)
        (out / "result.json").write_text(json.dumps(res, indent=2, ensure_ascii=False), encoding="utf-8")
        print(f"{'success' if ok else 'FAILED'}, {res['tokens']['total']:,} tokens, {res['seconds']:.0f} s")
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


def report(cfg, args):
    camp = ROOT / "results" / args.campaign
    info = json.loads((camp / "campaign.json").read_text(encoding="utf-8"))
    m = info["manifest"]
    rows = [json.loads(p.read_text(encoding="utf-8")) for p in sorted(camp.glob("*/*/run-*/result.json"))]
    tools = list(m["tools"])
    md = [f"# Campaign {args.campaign}", "",
          f"- Model: `{m['model']}`, effort `{m['effort']}`; Claude Code {m['claude_code_version']}",
          "- Tools: " + ", ".join(f"{t['label']} {t['version']}" for t in m["tools"].values()) + f"; Java {m['java_version']}",
          f"- Runs from {min((r['date'] for r in rows), default='-')} to {max((r['date'] for r in rows), default='-')}",
          f"- Limit per run: {m['limits']['minutes']} min, {m['limits']['tokens']:,} tokens", "",
          "Median (min – max) over the **successful** runs. A run succeeds when the agent's tests pass and the external "
          "acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on "
          "its easiest ones."]
    for s in SERIES:
        sub = {t: [r for r in rows if r["series"] == s and r["tool"] == t] for t in tools}
        if not any(sub.values()):
            continue
        good = {t: [r for r in sub[t] if r["success"]] for t in tools}
        md += ["", f"## Web {s}", "", "| | " + " | ".join(m["tools"][t]["label"] for t in tools) + " |",
               "|---|" + "---:|" * len(tools),
               "| Successful runs | " + " | ".join(f"{len(good[t])} / {len(sub[t])}" for t in tools) + " |",
               "| Stopped by the limit | " + " | ".join(str(sum(bool(r["stopped_by_limit"]) for r in sub[t])) for t in tools) + " |"]
        for label, get, fmt in METRICS:
            md.append(f"| {label} | " + " | ".join(cell(good[t], get, fmt) for t in tools) + " |")
        failed = [r for t in tools for r in sub[t] if not r["success"]]
        if failed:
            md += ["", "Failed runs:", ""]
            for r in failed:
                why = f"stopped by the {r['stopped_by_limit']} limit" if r["stopped_by_limit"] else \
                    r["acceptance"]["reason"] or \
                    ", ".join(c["name"] for c in r["acceptance"]["checks"] if not c["ok"]) or \
                    f"tests: {r['tests']['tests']} run, {r['tests']['failures']} failed"
                md.append(f"- {r['tool']} run {r['run']}: {why}")
        leaks = [r for t in tools for r in sub[t] if r["web_commands"]] if s == "closed" else []
        if leaks:
            md += ["", "Runs to check by hand: a shell command names an outside URL, on a host that builds need:", ""]
            md += [f"- {r['tool']} run {r['run']}: `{r['web_commands'][0].splitlines()[0]}`" for r in leaks]
    (camp / "report.md").write_text("\n".join(md) + "\n", encoding="utf-8")
    with open(camp / "runs.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["series", "tool", "run", "date", "success", "stopped_by_limit", *[x[0] for x in METRICS]])
        for r in rows:
            w.writerow([r["series"], r["tool"], r["run"], r["date"], r["success"], r["stopped_by_limit"] or "",
                        *[get(r) for _, get, _ in METRICS]])
    print(f"{len(rows)} runs: {camp / 'report.md'}")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--config", default=str(ROOT / "config.json"))
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("build").add_argument("--tools", nargs="+", choices=("jeka", "maven", "gradle"))
    sub.add_parser("smoke")
    for name in ("run", "plan", "report"):
        p = sub.add_parser(name)
        p.add_argument("--campaign", required=True)
        if name == "run":
            p.add_argument("--number", type=int, help="only this run number")
        if name != "report":
            p.add_argument("--runs", type=int, help="runs per tool and per series (default: config.json)")
            p.add_argument("--series", nargs="+", choices=SERIES, default=list(SERIES))
            p.add_argument("--tools", nargs="+", choices=("jeka", "maven", "gradle"))
    args = ap.parse_args()
    if not re.match(r"^[\w.-]+$", getattr(args, "campaign", "x")):
        sys.exit("Campaign name: letters, digits, '.', '_' and '-' only.")
    cfg = json.loads(pathlib.Path(args.config).read_text(encoding="utf-8"))
    {"build": lambda: build(cfg, args.tools), "smoke": lambda: smoke(cfg), "plan": lambda: print_plan(cfg, args), "run": lambda: run(cfg, args), "report": lambda: report(cfg, args)}[args.cmd]()


if __name__ == "__main__":
    main()
