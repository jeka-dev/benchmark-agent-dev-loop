"""The acceptance test of the Android benchmark, against a simulated application: right, then with each bug it must find."""
import pathlib
import sys
import tempfile
import unittest
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path[:0] = [str(ROOT), str(ROOT / "android")]
import acceptance_android as acceptance  # noqa: E402
import bench_android  # noqa: E402
from acceptance_android import Node  # noqa: E402


class FakePhone:
    """Notes application of the last step, with optional bugs."""

    def __init__(self, *bugs):
        self.bugs, self.db, self.az, self.draft, self.count = set(bugs), [], False, "", 0

    def uninstall(self):
        self.db, self.az, self.draft = [], False, ""

    def install(self, apk):
        if "destructive migration" in self.bugs and apk == "new":
            self.db = []

    def installed(self):
        return "other id" not in self.bugs

    def launch(self):
        pass

    def stop(self):
        self.draft = ""
        if "memory only" in self.bugs:
            self.db = []
        if "pin lost" in self.bugs:
            self.db = [(i, t, False) for i, t, _ in self.db]
        if "order lost" in self.bugs:
            self.az = False

    def reclaim(self):
        if "draft lost" in self.bugs or "configChanges" in self.bugs:
            self.draft = ""

    def rotate(self, landscape):
        if "draft lost" in self.bugs:
            self.draft = ""

    def rows(self):
        key = (lambda n: n[1] if "case" in self.bugs else n[1].lower()) if self.az else (lambda n: -n[0])
        return sorted(self.db, key=lambda n: (not n[2], key(n)))

    def screen(self):
        s = [Node(self.draft, "New note", "android.widget.EditText", 0, 0), Node("Add", "", "", 1, 1),
             Node("Sort: A-Z" if self.az else "Sort: newest", "", "", 2, 1)]
        for y, (_, t, pinned) in enumerate(self.rows(), 2):
            s += [Node(t, "", "", 0, y), Node("", ("Unpin " if pinned else "Pin ") + t, "", 1, y), Node("", "Delete " + t, "", 2, y)]
        return s

    def tap(self, node):
        if node.text == "Add":
            text = self.draft if "not trimmed" in self.bugs else self.draft.strip()
            if text or "blank" in self.bugs:
                self.count += 1
                self.db.append((self.count, text, False))
            if "field kept" not in self.bugs:
                self.draft = ""
        elif node.text.startswith("Sort"):
            self.az = not self.az
        elif node.desc.startswith("Delete "):
            self.db = [n for n in self.db if n[1] != node.desc[7:]]
        elif "in " in node.desc:
            name = node.desc.split("in ", 1)[1]
            self.db = [(i, t, not p if t == name else p) for i, t, p in self.db]

    def type(self, text):
        self.draft += text


def failed(*bugs, step=4, previous="old"):
    return [c["name"] for c in acceptance.run(FakePhone(*bugs), "new", step, previous, patience=0) if not c["ok"]]


class Acceptance(unittest.TestCase):
    def test_right_application(self):
        self.assertEqual([], failed())
        self.assertEqual([], failed(step=1, previous=None))

    def test_each_bug_is_found(self):
        for bug, name in {
            "other id": "the application is installed and starts",
            "not trimmed": "notes are added, trimmed, the newest first",
            "field kept": "the field is emptied",
            "blank": "a blank note is ignored",
            "memory only": "notes are kept after a restart",
            "pin lost": "a note stays pinned after a restart",
            "case": "notes are sorted A-Z ignoring case, pinned first",
            "order lost": "the order is kept after a restart",
            "draft lost": "the draft is kept when the phone is rotated",
            "configChanges": "the draft is kept when the process is reclaimed",
            "destructive migration": "the notes of the version before are kept by the update",
        }.items():
            self.assertIn(name, failed(bug), bug)

    def test_unreadable_screen_is_not_a_failed_check(self):
        class Broken(FakePhone):
            def screen(self):
                raise acceptance.Unreadable("the screen could not be read")
        with self.assertRaises(acceptance.Unreadable):
            acceptance.run(Broken(), "new", 1, patience=0)

    def test_dump(self):
        xml = '<hierarchy><node text="" content-desc="New note" class="android.widget.EditText" bounds="[0,100][200,300]"/></hierarchy>'
        self.assertEqual([Node("", "New note", "android.widget.EditText", 100, 200)], acceptance.nodes(xml))

    def test_apks(self):
        with tempfile.TemporaryDirectory() as d:
            for name in ("app-debug.apk", "app-release-unsigned.apk", "app-debug-androidTest.apk"):
                with zipfile.ZipFile(pathlib.Path(d, name), "w") as z:
                    z.writestr("AndroidManifest.xml", "")
                    z.writestr("classes.dex", "")
            self.assertEqual(["app-debug.apk"], [p.name for p in acceptance.apks(pathlib.Path(d))])


class Classify(unittest.TestCase):
    def test_commands(self):
        for cmd, kind in {
            "jeka project: pack": "build",
            "jeka project: pack android: run": "build",
            "./jeka android: run": "device",
            "jeka android: emulator 2>&1 | tail -5": "device",
            "jeka android: input text=hello && jeka android: uiDump": "device",
            "jeka android: input tap=5,6; jeka project: pack": "build",
            "jeka android: lint": "build",
            "cd emu && (time timeout 300 jeka android: emulator) 2>&1 | tail -6": "device",
            "(time jeka project: test pack --clean) > b.log 2>&1": "build",
            "jeka android: --doc": "help",
            "./gradlew assembleDebug && adb install app.apk": "build",
            "adb shell input tap 5 6": "device",
            "nohup emulator -avd x &": "device",
            "ls": "other",
        }.items():
            self.assertEqual(kind, bench_android.classify(cmd), cmd)


if __name__ == "__main__":
    unittest.main()
