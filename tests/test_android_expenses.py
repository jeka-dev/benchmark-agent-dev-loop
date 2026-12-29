"""The acceptance test of the expenses and split applications, against simulated ones: right, then with bugs it must find."""
import pathlib
import sys
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path[:0] = [str(ROOT), str(ROOT / "android")]
import acceptance_expenses as expenses  # noqa: E402
from acceptance_android import Node  # noqa: E402


def cents(text):
    text = text.strip().replace(",", ".")
    try:
        return round(float(text) * 100)
    except ValueError:
        return 0


class FakePhone:
    """Both applications of the last step, with optional bugs."""

    def __init__(self, *bugs):
        self.bugs, self.packages, self.app, self.tags = set(bugs), set(), None, {}
        self.clear()

    def clear(self):
        self.rows, self.shown, self.fields, self.focus, self.answer = [], [], {}, None, ""

    def use(self, app):
        self.app = app

    def uninstall_all(self):
        self.packages.clear()

    def install(self, _):
        self.packages.add(self.app)

    def installed(self):
        return self.app in self.packages

    def allow_notifications(self):
        pass

    def language(self, tag):
        self.tags[self.app] = tag

    def notifications(self):
        return self.shown

    def launch(self):
        self.fields, self.answer = {}, ""
        if "forgets" in self.bugs:
            self.rows = []

    def stop(self):
        pass

    @property
    def words(self):
        return expenses.FRENCH if self.tags.get(self.app) == "fr-FR" and "english only" not in self.bugs else expenses.ENGLISH

    def money(self, value):
        text = f"{value / 100:.2f} €"
        return text.replace(".", ",") if self.words is expenses.FRENCH and "point" not in self.bugs else text

    def total(self):
        return self.words["total"] + self.money(sum(c for _, c in self.rows))

    def screen(self):
        w = self.words
        if self.app == expenses.SPLIT:
            return [Node(w["split"], "", "", 0, 0), Node("", w["amount"], "", 0, 1), Node("", w["people"], "", 0, 2),
                    Node(w["split"], "", "", 0, 3), Node(self.answer, "", "", 0, 4)]
        found = [Node("", w["label"], "", 0, 1), Node("", w["amount"], "", 0, 2), Node(w["add"], "", "", 0, 3), Node(self.total(), "", "", 0, 4)]
        for y, (label, value) in enumerate(self.rows, 5):
            found += [Node(label, "", "", 0, y), Node(self.money(value).replace(" ", "\u00a0"), "", "", 1, y), Node("", w["delete"] + label, "", 2, y)]
        return found

    def tap(self, node):
        w, name = self.words, node.desc or node.text
        if name in (w["label"], w["amount"], w["people"]):
            self.focus = name
        elif name.startswith(w["delete"]):
            self.rows = [r for r in self.rows if r[0] != name[len(w["delete"]):]]
        elif name == w["add"]:
            label, value = self.fields.get(w["label"], "").strip(), cents(self.fields.get(w["amount"], ""))
            if label and value > 0 or "accepts all" in self.bugs:
                before = sum(c for _, c in self.rows)
                self.rows.insert(0, (label, value))
                limit = 9999 if "limit" in self.bugs else 10000
                if before <= limit < before + value and "no notification" not in self.bugs:
                    self.shown = [(w["budget"], self.total())]
                self.fields = {}
        elif name == w["split"] and node.y:
            value, people = cents(self.fields.get(w["amount"], "")), self.fields.get(w["people"], "")
            up = 0 if "rounds down" in self.bugs else int(people or 0) - 1
            self.answer = w["pays"] + self.money((value + up) // int(people)) if value and people != "0" else w["invalid"]

    def type(self, text):
        self.fields[self.focus] = text


def failed(*bugs, step=4, missing=()):
    apks = {p: p for p in expenses.APKS[step]}
    return " | ".join(f"{c['name']} {c['detail']}" for c in expenses.run(FakePhone(*bugs), apks, step, missing, patience=0) if not c["ok"])


class Acceptance(unittest.TestCase):
    def test_right_applications(self):
        for step in (1, 2, 3, 4):
            self.assertEqual("", failed(step=step), step)

    def test_each_bug_is_found(self):
        for bug, name in {"forgets": "kept after a restart", "accepts all": "not valid is ignored", "english only": "in French",
                          "point": "in French, with a comma", "limit": "exactly 100", "no notification": "over 100",
                          "rounds down": "rounded up"}.items():
            self.assertIn(name, failed(bug), bug)
        self.assertIn("shared module", failed(missing=["tests in core"]))

    def test_missing_parts(self):
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            for f in ("core/src/main/kotlin/A.kt", "core/build/test/B.kt", "split/src/main/kotlin/C.kt"):
                (d / f).parent.mkdir(parents=True)
                (d / f).touch()
            self.assertEqual(["tests in core"], expenses.missing_parts(d))
