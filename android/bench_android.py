#!/usr/bin/env python3
"""Android benchmark: an agent creates then evolves an application with JeKa and Gradle.

  bench_android.py build                     build the Docker images
  bench_android.py smoke                     build and test the reference application with each tool, without any agent
  bench_android.py run    --campaign NAME    run what is missing in the campaign
  bench_android.py report --campaign NAME    write report.md and runs.csv

`--scenario`, before the command: notes (Compose, Room), the default, weather (XML views, network, editions, R8)... or antennapod
(changes in an existing application of 36 modules).

Uses the harness of ../bench.py. Needs also /dev/kvm, and ANDROID_HOME with the emulator and the system image of the acceptance test.
"""
import argparse
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import uuid

HERE = pathlib.Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent)]
import acceptance_android as acceptance  # noqa: E402
import acceptance_bookmarks as bookmarks  # noqa: E402
import acceptance_expenses as expenses  # noqa: E402
import acceptance_flashcards as flashcards  # noqa: E402
import acceptance_weather as weather  # noqa: E402
import bench  # noqa: E402
import antennapod  # noqa: E402
import downloads  # noqa: E402

TOOLS = ("jeka", "gradle")
# Not builds: their time and output would be counted as such with JeKa, and not with adb.
DEVICE_COMMANDS = {"emulator", "emulatorStop", "devices", "install", "run", "stop", "uninstall", "logcat", "screenshot",
                   "uiDump", "input"}
classify_command = bench.classify


def classify(command):
    """As bench.classify, with 'device' for what only drives a device."""
    kind = classify_command(command)
    if kind == "build":
        builds = [seg.strip(" \t(){}").split() for seg in bench.SEGMENT.split(command) if classify_command(seg) == "build"]
        if all(only_device(words) for words in builds):
            return "device"
    elif kind == "other" and re.search(r"(^|[\s/;&|(])(adb|emulator|avdmanager)\s", command):
        return "device"
    return kind


def only_device(words):
    names = [os.path.basename(w.strip("(){}")) for w in words]
    if "jeka" not in names:
        return False
    args = [w for w in (x.strip("(){}") for x in words[names.index("jeka") + 1:]) if not w.startswith("-") and "=" not in w and not re.search(r"[<>]", w)]
    return args[:1] == ["android:"] and all(a in DEVICE_COMMANDS for a in args[1:] if a != "android:") and len(args) > 1


def on_emulator(out, check):
    """Runs the checks on an emulator of the host. A failure of the emulator says nothing about the application: they are run
    again, then the run stops, and is not counted."""
    for attempt in (1, 2):
        try:
            with acceptance.Device(out / "emulator.log") as device:
                checks = check(device)
                log = device.adb("logcat", "-d", "-b", "crash", check=False)
                (out / "app-log.txt").write_text(log, encoding="utf-8")
            if acceptance.SYSTEM_CRASH in log and not all(c["ok"] for c in checks):
                raise acceptance.Unreadable("the Android system of the emulator crashed")
            return {"accepted": all(c["ok"] for c in checks), "reason": None, "checks": checks}
        except (acceptance.Unreadable, RuntimeError, OSError, subprocess.SubprocessError) as e:
            if attempt == 2:
                return {"accepted": False, "reason": None, "checks": [],
                        "infrastructure": f"the emulator of the acceptance test failed twice ({(str(e).splitlines() or [repr(e)])[0]})"}


def accept_notes(app, out, step):
    """Installs the APK on an emulator of the host, and uses it."""
    found = acceptance.apks(app)
    if not found:
        return {"accepted": False, "reason": "no debug APK", "checks": []}
    apk = out / "app.apk"  # not committed: the next step installs its own over it
    shutil.copy(found[0], apk)
    before = out.parent / bench.STEPS[step - 2] / "app.apk" if step > 1 else None
    return {"apk": str(found[0].relative_to(app)), "apk_bytes": apk.stat().st_size,
            **on_emulator(out, lambda device: acceptance.run(device, apk, step, before if before and before.exists() else None))}


def accept_weather(app, out, step):
    """Checks the APKs of the step in dist, then uses them on an emulator of the host, with a server that can be stopped."""
    paths = {package: app / "dist" / f"{name}.apk" for name, package, _ in weather.APKS[step]}
    missing = [f"dist/{p.name}" for p in paths.values() if not p.is_file()]
    if missing:
        return {"accepted": False, "reason": "missing: " + ", ".join(missing), "checks": []}
    sdk = pathlib.Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
    try:
        infos = {package: weather.describe(sdk, p) for package, p in paths.items()}
    except (subprocess.CalledProcessError, TypeError) as e:
        return {"accepted": False, "reason": f"not a valid APK: {e}", "checks": []}
    debug = {package: p.stat().st_size for package, p in ((weather.FREE, app / "dist/free-debug.apk"), (weather.PAID, app / "dist/paid-debug.apk"))
             if p.is_file()}
    leaks = weather.files_with_password(app)
    return {"apks": {p.name: infos[package] for package, p in paths.items()},
            **on_emulator(out, lambda device: weather.run(device, weather.Server(), paths, infos, step, debug, leaks))}


def accept_expenses(app, out, step):
    """Uses the applications of the step, from dist, on an emulator of the host."""
    paths = {package: app / "dist" / f"{name}.apk" for package, name in expenses.APKS[step].items()}
    missing = [f"dist/{p.name}" for p in paths.values() if not p.is_file()]
    if missing:
        return {"accepted": False, "reason": "missing: " + ", ".join(missing), "checks": []}
    return on_emulator(out, lambda device: expenses.run(device, paths, step, expenses.missing_parts(app) if step >= 2 else []))


def accept_bookmarks(app, out, step):
    """Uses the application of dist on an emulator of the host, then updates the one of the step before."""
    built = app / "dist/bookmarks-debug.apk"
    if not built.is_file():
        return {"accepted": False, "reason": "missing: dist/bookmarks-debug.apk", "checks": []}
    apk = out / "app.apk"  # not committed: the next step installs its own over it
    shutil.copy(built, apk)
    before = out.parent / bench.STEPS[step - 2] / "app.apk" if step > 1 else None
    return on_emulator(out, lambda device: bookmarks.run(device, apk, step, before if before and before.exists() else None,
                                                         bookmarks.device_tests(app)))


def accept_flashcards(app, out, step):
    """Uses the application of dist on an emulator of the host, then updates the one of the step before."""
    built = app / "dist/flashcards-debug.apk"
    if not built.is_file():
        return {"accepted": False, "reason": "missing: dist/flashcards-debug.apk", "checks": []}
    apk = out / "app.apk"  # not committed: the next step installs its own over it
    shutil.copy(built, apk)
    before = out.parent / bench.STEPS[step - 2] / "app.apk" if step > 1 else None
    return on_emulator(out, lambda device: flashcards.run(device, apk, step, before if before and before.exists() else None,
                                                          bookmarks.device_tests(app)))


# Files of each scenario: its prompts, its reference application, its acceptance test
SCENARIOS = {"notes": ("scenario", "reference", accept_notes), "weather": ("scenario-weather", "reference-weather", accept_weather),
             "expenses": ("scenario-expenses", "reference-expenses", accept_expenses),
             "bookmarks": ("scenario-bookmarks", "reference-bookmarks", accept_bookmarks),
             "flashcards": ("scenario-flashcards", "reference-flashcards", accept_flashcards),
             "antennapod": ("scenario-antennapod", None, antennapod.accept)}


def configure(scenario="notes"):
    """Makes the harness run this scenario."""
    global REFERENCE
    prompts, reference, accept = SCENARIOS[scenario]
    REFERENCE = HERE / reference if reference else None
    bench.SCENARIO, bench.RESULTS, bench.PREFIX = HERE / prompts, HERE / "results", "agentbench-android"
    bench.STEPS = [p.stem for p in sorted(bench.SCENARIO.glob("[0-9]-*.md"))]
    bench.RUN_OPTIONS = ["--device", "/dev/kvm"]
    bench.accept, bench.classify = accept, classify
    bench.build_checks = lambda *_: []


def build(cfg, tools, scenario="notes"):
    for target in [*tools, "gateway"]:
        tool = cfg["tools"].get(target, {})
        values = {"JAVA_VERSION": cfg["java_version"], "CLAUDE_CODE_VERSION": cfg["claude_code_version"],
                  "TOOL_VERSION": tool.get("version"), "PLUGIN_VERSION": tool.get("plugin_version"), "PLUGIN_REF": tool.get("plugin_ref"),
                  "JEKA_REF": tool.get("ref")}
        args = [a for k, v in values.items() if v for a in ("--build-arg", f"{k}={v}")]
        print(f"== image {target}", flush=True)
        args += ["--build-context", f"downloads={downloads.folder('jeka-build')}", "-f", str(HERE / "Dockerfile"), str(HERE.parent / "gateway")]
        subprocess.run(["docker", "build", "--target", target, "-t", bench.image(target), *args], check=True)
        if target == "jeka":
            # Already built, for the image above
            subprocess.run(["docker", "build", "--target", "jeka-build", "-t", bench.image("jeka-build"), *args], check=True)
            downloads.save(bench.image("jeka-build"), downloads.JEKA_BUILD, "jeka-build")
        if scenario == "antennapod" and target != "gateway":
            base = bench.image(target) + "-base"
            subprocess.run(["docker", "tag", bench.image(target), base], check=True)
            antennapod.build_image(target, base)


SMOKE = {
    # The build files are those of the guide of the plugin, as an agent reads them
    "jeka": """
        cd /tmp; jeka -cp=dev.jeka:android-plugin:PLUGIN_VERSION android: guide > guide.md; cd /work; node guide.js
        # As the agents do: the emulator starts during the first build, and both download the Kotlin compiler
        (code=0; jeka android: emulator > /tmp/emu.log 2>&1 || code=$?; echo $code > /tmp/emu.code) &
        jeka project: test pack
        while [ ! -s /tmp/emu.code ]; do sleep 1; done
        cat /tmp/emu.log; [ "$(cat /tmp/emu.code)" = 0 ]
        jeka android: run; jeka android: emulatorStop""",
    "gradle": "gradle -q wrapper && ./gradlew -q testDebugUnitTest assembleDebug && "
              "echo no | avdmanager create avd -n smoke -k 'system-images;android-36;default;x86_64' > /dev/null && "
              "(nohup emulator -avd smoke -no-window -no-audio -gpu swiftshader_indirect > /tmp/emulator.log 2>&1 &) && "
              "timeout 300 adb wait-for-device shell 'while [ \"$(getprop sys.boot_completed)\" != 1 ]; do sleep 1; done' && "
              "adb install $(find . -name '*-debug.apk' | head -1) && adb emu kill",
}


def smoke(cfg, tools, scenario):
    """The reference application with each tool, through the closed network: build, tests, emulator in the container, acceptance."""
    if scenario == "antennapod":
        for tool in tools:
            antennapod.smoke(cfg, tool)
        return
    failed = []
    for tool in tools:
        rid = uuid.uuid4().hex[:8]
        net, gw, box = (f"{bench.PREFIX}-{x}-{rid}" for x in ("net", "gw", "box"))
        out = pathlib.Path(tempfile.mkdtemp())
        try:
            ip = bench.start_gateway(cfg, gw, net, True)
            hosts = [a for h in cfg["allowed_hosts"] for a in ("--add-host", f"{h}:{ip}")]
            bench.docker("run", "-d", "--init", "--name", box, "--network", net, *bench.RUN_OPTIONS, *hosts, bench.image(tool),
                         "sleep", "infinity")
            bench.supply(box, "/work", REFERENCE / "app")
            bench.supply(box, "/work", REFERENCE / tool)
            commands = (SMOKE[tool] if scenario == "notes" else "bash build.sh").replace(
                "PLUGIN_VERSION", cfg["tools"][tool].get("plugin_version", ""))
            bench.supply(box, "/work", bench.SCENARIO / "files/3-release")
            script = "set -e; if curl -s -m 5 -o /dev/null https://jeka.dev; then echo The web is not closed; exit 9; fi; claude --version; "
            r = subprocess.run(["docker", "exec", box, "bash", "-c", script + commands], stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, text=True, errors="replace")
            problems = [f"exit code {r.returncode}:\n{r.stdout[-6000:]}"] if r.returncode else []
            app = out / "app"
            bench.docker("cp", f"{box}:/work/.", str(app))
            bench.docker("stop", "-t", "5", box)  # its emulator, if any is left
            tests = bench.test_reports(app)
            if not tests["tests"] or tests["failures"]:
                problems.append(f"tests: {tests}")
            step_dir = out / bench.STEPS[-1]
            step_dir.mkdir()
            try:
                acc = bench.accept(app, step_dir, len(bench.STEPS))
            except (RuntimeError, OSError, subprocess.SubprocessError) as e:
                acc = {"accepted": False, "reason": repr(e), "checks": []}
            if not acc["accepted"]:
                problems.append(f"acceptance: {acc['reason'] or acc.get('infrastructure')} {[c for c in acc['checks'] if not c['ok']]}")
            refused = sorted({x["refused"] or "?" for x in map(json.loads, bench.docker("logs", gw).stdout.splitlines()) if "refused" in x})
            print(r.stdout[-5000:])
            print(f"{tool}: {'FAILED' if problems else 'ok'}, {len(acc['checks'])} checks, {tests['tests']} tests, refused hosts: {refused}",
                  *problems, sep="\n  ", flush=True)
            if problems:
                failed.append(tool)
        finally:
            bench.docker("rm", "-f", box, gw, check=False)
            bench.docker("network", "rm", net, check=False)
            shutil.rmtree(out, ignore_errors=True)
    if failed:
        sys.exit("Smoke test failed: " + ", ".join(failed))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model")
    ap.add_argument("--effort")
    ap.add_argument("--scenario", choices=SCENARIOS, default="notes")
    sub = ap.add_subparsers(dest="cmd", required=True)
    for name in ("build", "smoke", "run", "plan", "report"):
        p = sub.add_parser(name)
        p.add_argument("--tools", nargs="+", choices=TOOLS, default=list(TOOLS))
        if name in ("run", "plan", "report"):
            p.add_argument("--campaign", required=True)
            p.add_argument("--runs", type=int)
            p.add_argument("--series", nargs="+", choices=bench.SERIES, default=["closed"])
            p.add_argument("--number", type=int, help="only this run number")
    args = ap.parse_args()
    if not re.match(r"^[\w.-]+$", getattr(args, "campaign", "x")):
        sys.exit("Campaign name: letters, digits, '.', '_' and '-' only.")
    cfg = json.loads((HERE / "config.json").read_text(encoding="utf-8"))
    cfg["model"], cfg["effort"] = args.model or cfg["model"], args.effort or cfg["effort"]
    configure(args.scenario)
    if args.scenario == "antennapod":
        antennapod.configure(cfg)
    {"build": lambda: build(cfg, args.tools, args.scenario), "smoke": lambda: smoke(cfg, args.tools, args.scenario), "run": lambda: bench.run(cfg, args),
     "plan": lambda: bench.print_plan(cfg, args), "report": lambda: bench.report(cfg, args)}[args.cmd]()


if __name__ == "__main__":
    main()
