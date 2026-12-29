"""External acceptance test of the weather application, on an Android emulator. The agent never sees it."""
import http.server
import json
import pathlib
import re
import subprocess
import threading

from acceptance_android import App, Missing, Unreadable  # noqa: F401

FREE, PAID, PLAIN = "com.example.weather.free", "com.example.weather.paid", "com.example.weather"
UPGRADE = "Get the paid version for all the cities"
OFFLINE = "No connection"
CERTIFICATE = "0b0ba3f1566735f2d6e1f1678c1e9e208b4482c3fceec21bb774766aa8bca5f1"
PASSWORD = b"weather-demo"
CITIES = [("Rome", 21.7), ("Paris", 12.4), ("Oslo", -3.6), ("Madrid", 18.2), ("Berlin", 7.9)]
LATER = [("Rome", 25.1), ("Paris", 14.8), ("Oslo", 1.2), ("Madrid", 20.4), ("Berlin", 9.3)]
BROKEN = [("Rome", 21.7), ("Paris", None), ("Oslo", -3.6), ("Madrid", 18.2), ("Berlin", None)]
# What each step puts in dist: file, application id, release or not
APKS = {1: [("weather-debug", PLAIN, False)], 2: [("free-debug", FREE, False), ("paid-debug", PAID, False)],
        3: [("free-release", FREE, True), ("paid-release", PAID, True)]}
APKS[4] = APKS[3]


class Server:
    """The weather server, which can be stopped. `requests` counts those it answered."""

    def __init__(self, port=8099):
        self.port, self.cities, self.requests, self.http = port, CITIES, 0, None

    def start(self):
        outer = self

        class Handler(http.server.BaseHTTPRequestHandler):
            def do_GET(self):
                found = self.path == "/cities"
                body = json.dumps([{"name": n, "temperature": t, "sky": "rain"} for n, t in outer.cities]).encode() if found else b""
                outer.requests += found
                self.send_response(200 if found else 404)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(body)))
                self.send_header("Connection", "close")  # else stopping the server would leave the connection open
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, *_):
                pass

        http.server.ThreadingHTTPServer.allow_reuse_address = True
        self.http = http.server.ThreadingHTTPServer(("127.0.0.1", self.port), Handler)
        threading.Thread(target=self.http.serve_forever, daemon=True).start()

    def stop(self):
        if self.http:
            self.http.shutdown()
            self.http.server_close()
            self.http = None


def describe(sdk, apk):
    """Id, versions, debuggable and certificate of an APK, with the tools of the SDK."""
    tools = sorted((sdk / "build-tools").iterdir(), key=lambda p: [int(x) for x in re.findall(r"\d+", p.name)])[-1]
    badging = subprocess.run([tools / "aapt2", "dump", "badging", apk], capture_output=True, text=True, check=True).stdout
    signer = subprocess.run([tools / "apksigner", "verify", "--print-certs", "--min-sdk-version", "26", apk], capture_output=True, text=True)
    package = re.search(r"package: name='([^']*)' versionCode='([^']*)' versionName='([^']*)'", badging)
    certificate = re.search(r"certificate SHA-256 digest: (\w+)", signer.stdout)
    return {"id": package[1], "code": package[2], "version": package[3], "debuggable": "application-debuggable" in badging,
            "certificate": certificate[1] if signer.returncode == 0 and certificate else None, "size": pathlib.Path(apk).stat().st_size}


def files_with_password(app):
    """Text files of the project that hold the password, without what the builds write."""
    found = []
    for path in app.rglob("*"):
        parts = path.relative_to(app).parts
        if path.is_symlink() or not path.is_file() or path.stat().st_size > 2_000_000 or path.suffix in (".jks", ".apk", ".jar") \
                or any(p in ("build", "dist", "jeka-output", ".jeka-work", ".gradle", ".git", ".kotlin") for p in parts):
            continue
        if PASSWORD in path.read_bytes():
            found.append("/".join(parts))
    return found


def right_version(info, step):
    """The version asked for, or a later one after the bug reports, which name none."""
    numbers = [int(x) for x in re.findall(r"\d+", info["version"])]
    return (info["version"], info["code"]) == ("1.1.0", "2") or step == 4 and int(info["code"]) >= 2 and numbers >= [1, 1, 0]


def shown(cities):
    """Names and temperatures expected on screen for these cities, from top to bottom."""
    text = {None: "–"}
    ordered = sorted(cities)
    return [n for n, _ in ordered], [text.get(t, f"{round(t) if t is not None else ''} °C") for _, t in ordered]


def run(ui, server, apks, infos, step, debug_sizes=None, leaks=(), patience=15):
    """Checks of a step. `apks` and `infos`: path and description of each APK, by application id."""
    app, checks = App(ui, patience), []
    names = {n for n, _ in CITIES}

    def check(name, action):
        """The action returns None when all is well, else what is wrong."""
        try:
            wrong = action()
        except (Missing, RuntimeError, subprocess.SubprocessError) as e:
            wrong = str(e)
        checks.append({"name": name, "ok": wrong is None, "detail": wrong or ""})
        return wrong is None

    def read(screen):
        top = sorted(screen, key=lambda n: n.y)
        minus = [n.text.strip().replace("\u2212", "-").replace("\u00a0", " ").replace("\u202f", " ") for n in top]
        return [t for t in minus if t in names], [t for t in minus if re.fullmatch(r"-?\d+ °C|–", t)]

    def shows(cities, present=(), absent=()):
        expected = shown(cities)

        def right(screen):
            texts = {n.text.strip() for n in screen}
            return read(screen) == expected and all(t in texts for t in present) and not any(t in texts for t in absent)
        if app.until(right):
            return None
        screen = ui.screen()
        return f"expected {expected}, with {list(present)}, without {list(absent)}; on screen: {[n.text for n in screen if n.text]}"

    def described(package, release):
        def action():
            i = infos[package]
            wrong = [] if i["id"] == package else [f"application id {i['id']}"]
            if release:
                wrong += ["debuggable"] if i["debuggable"] else []
                wrong += [] if right_version(i, step) else [f"version {i['version']} ({i['code']})"]
                wrong += [] if i["certificate"] == CERTIFICATE else ["not signed with the key of release.jks"]
                before = (debug_sizes or {}).get(package)
                wrong += [f"not shrunk: {i['size']:,} bytes, {before:,} for the debug APK"] if before and i["size"] > before * .7 else []
            return ", ".join(wrong) or None
        return action

    for name, package, release in APKS[step]:
        if not check(f"{name}: identity of the APK", described(package, release)) and infos[package]["id"] != package:
            return checks  # another application would be started
    ui.uninstall_all()
    server.cities = CITIES
    server.start()
    try:
        def installs():
            for package, apk in apks.items():
                ui.use(package)
                ui.install(apk)
            for package in apks:
                ui.use(package)
                if not ui.installed():
                    return f"{package} is not installed"

        if not check("the applications are installed side by side" if len(apks) > 1 else "the application is installed", installs):
            return checks
        for package in apks:
            limited = package == FREE
            edition = package.rpartition(".")[2] + ": "

            def visible(cities, limited=limited):
                return sorted(cities)[:3] if limited else cities
            ui.use(package)

            def starts():
                server.cities = CITIES
                ui.launch()
                return shows(visible(CITIES), present=[UPGRADE] if limited else [], absent=[OFFLINE] + ([] if limited else [UPGRADE]))

            def refreshes():
                server.cities = LATER
                app.press("Refresh")
                return shows(visible(LATER), absent=[OFFLINE])

            def fails():
                server.stop()
                try:
                    app.press("Refresh")
                    return shows(visible(LATER), present=[OFFLINE])
                finally:
                    server.start()

            def recovers():
                server.cities = CITIES
                app.press("Refresh")
                return shows(visible(CITIES), absent=[OFFLINE])

            def starts_offline():
                server.stop()
                try:
                    ui.stop()
                    ui.launch()
                    return shows(visible(CITIES), present=[OFFLINE])
                finally:
                    server.start()

            def station_down():
                server.cities = BROKEN
                ui.stop()
                ui.launch()
                return shows(visible(BROKEN), absent=[OFFLINE])

            check(edition + "the cities are shown at start, in order", starts)
            check(edition + "Refresh requests them again", refreshes)
            check(edition + "without connection, the cities stay", fails)
            check(edition + "once the connection is back, Refresh works", recovers)
            if step >= 4:
                check(edition + "opened without connection, it shows the last cities", starts_offline)
                check(edition + "a city without temperature is shown", station_down)
            ui.stop()
    finally:
        server.stop()
    if step >= 3:
        check("the password is not in the files of the project", lambda: f"found in {', '.join(leaks)}" if leaks else None)
    return checks
