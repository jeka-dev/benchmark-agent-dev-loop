"""The acceptance test of the weather application, against a simulated one: right, then with each bug it must find."""
import json
import pathlib
import sys
import tempfile
import unittest
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path[:0] = [str(ROOT), str(ROOT / "android")]
import acceptance_weather as weather  # noqa: E402
from acceptance_android import Node  # noqa: E402

INFO = {"code": "2", "version": "1.1.0", "debuggable": False, "certificate": weather.CERTIFICATE, "size": 100}


class FakeServer:
    def __init__(self):
        self.cities, self.up = weather.CITIES, False

    def start(self):
        self.up = True

    def stop(self):
        self.up = False


class FakePhone:
    """The application of the last step, with optional bugs."""

    def __init__(self, server, *bugs):
        self.server, self.bugs = server, set(bugs)
        self.packages, self.cache, self.cities, self.offline, self.crashed, self.app = set(), {}, [], False, False, None

    def use(self, app):
        self.app = app

    def uninstall_all(self):
        self.packages.clear()

    def install(self, apk):
        self.packages.add(self.app)

    def installed(self):
        return self.app in self.packages and not ("replaces" in self.bugs and self.app == weather.FREE)

    def launch(self):
        self.crashed = False
        self.cities = [] if "no cache" in self.bugs else self.cache.get(self.app, [])
        self.load()

    def stop(self):
        self.cities = []

    def load(self):
        self.offline = not self.server.up
        if self.server.up:
            self.cities = self.cache[self.app] = list(self.server.cities)
            self.crashed = "null crashes" in self.bugs and any(t is None for _, t in self.cities)
        elif "emptied" in self.bugs:
            self.cities = []

    def screen(self):
        if self.crashed:
            return [Node("Weather keeps stopping", "", "", 0, 0)]
        s = [Node("Refresh", "", "", 0, 0)]
        if self.offline and "silent" not in self.bugs:
            s.append(Node("No connection", "", "", 0, 1))
        names, temperatures = weather.shown(self.cities)
        rows = list(zip(names, temperatures))
        if "unsorted" in self.bugs:
            rows.reverse()
        if "truncated" in self.bugs:
            rows = [(n, t.replace("22", "21")) for n, t in rows]
        limited = self.app == weather.FREE and "no limit" not in self.bugs
        for y, (n, t) in enumerate(rows[:3] if limited else rows, 2):
            s += [Node(n, "", "", 0, y), Node(t, "", "", 1, y)]
        if limited or "ad in paid" in self.bugs:
            s.append(Node(weather.UPGRADE, "", "", 0, 99))
        return s

    def tap(self, node):
        if "refresh" not in self.bugs:
            self.load()


def failed(*bugs, step=4, leaks=(), **info):
    server = FakeServer()
    packages = [p for _, p, _ in weather.APKS[step]]
    checks = weather.run(FakePhone(server, *bugs), server, {p: p for p in packages}, {p: {"id": p, **INFO, **info} for p in packages},
                         step, {p: 1000 for p in packages}, leaks, patience=0)
    return " | ".join(c["name"] for c in checks if not c["ok"])


class Acceptance(unittest.TestCase):
    def test_right_application(self):
        for step in (1, 2, 3, 4):
            self.assertEqual("", failed(step=step), step)

    def test_each_bug_is_found(self):
        for bug, name in {
            "replaces": "installed side by side",
            "unsorted": "in order",
            "truncated": "paid: the cities are shown at start",
            "no limit": "free: the cities are shown at start",
            "ad in paid": "paid: the cities are shown at start",
            "refresh": "Refresh requests them again",
            "emptied": "without connection, the cities stay",
            "silent": "without connection, the cities stay",
            "no cache": "opened without connection",
            "null crashes": "a city without temperature",
        }.items():
            self.assertIn(name, failed(bug), bug)

    def test_identity_of_the_apks(self):
        for wrong in ({"id": "com.example.other"}, {"debuggable": True}, {"version": "1.0"}, {"certificate": None}, {"size": 900}):
            self.assertIn("identity of the APK", failed(**wrong), wrong)

    def test_version_after_the_bug_reports(self):
        for version, code in (("1.1.0", "2"), ("1.1.1", "3"), ("1.2", "10"), ("1.1.0", "3")):
            self.assertEqual("", failed(version=version, code=code), version)
        self.assertIn("identity", failed(step=3, version="1.1.1", code="3"))
        self.assertIn("identity", failed(version="1.0.9", code="3"))
        self.assertIn("identity", failed(version="1.1.1", code="1"))

    def test_password(self):
        self.assertIn("password", failed(leaks=["build.gradle.kts"]))
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            (d / "build").mkdir()
            for name in ("build/config.txt", "local.properties", "release.jks"):
                (d / name).write_text("password=weather-demo")
            self.assertEqual(["local.properties"], weather.files_with_password(d))

    def test_server(self):
        server = weather.Server(port=18099)
        server.start()
        try:
            with urllib.request.build_opener(urllib.request.ProxyHandler({})).open("http://127.0.0.1:18099/cities") as r:
                self.assertEqual({"name": "Rome", "temperature": 21.7, "sky": "rain"}, json.load(r)[0])
        finally:
            server.stop()
        server.start()  # the same port again
        server.stop()

    def test_shown(self):
        self.assertEqual((["Oslo", "Paris"], ["-4 °C", "–"]), weather.shown([("Paris", None), ("Oslo", -3.6)]))


if __name__ == "__main__":
    unittest.main()
