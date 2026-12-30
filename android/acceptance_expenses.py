"""External acceptance test of the expenses and split applications, on an Android emulator. The agent never sees it."""
import re
import subprocess
import time

from acceptance_android import App, Missing

EXPENSES, SPLIT = "com.example.expenses", "com.example.split"
APKS = {1: {EXPENSES: "expenses-debug"}, 2: {EXPENSES: "expenses-debug", SPLIT: "split-debug"}}
APKS[3] = APKS[4] = APKS[2]
ENGLISH = {"label": "Label", "amount": "Amount", "people": "People", "add": "Add", "delete": "Delete ", "total": "Total: ",
           "split": "Split", "pays": "Each pays ", "invalid": "Invalid", "budget": "Budget exceeded"}
FRENCH = {"label": "Libellé", "amount": "Montant", "people": "Personnes", "add": "Ajouter", "delete": "Supprimer ", "total": "Total : ",
          "split": "Partager", "pays": "Chacun paie ", "invalid": "Montant ou nombre invalide", "budget": "Budget dépassé"}


def plain(text):
    """Without the unbreakable spaces that a translator puts before ':' and '€'."""
    return re.sub(r"[\u00a0\u202f\u2009]", " ", text or "").strip()


def missing_parts(app):
    """What the project must hold from the second step: the sources and the tests of the shared module, and the second application."""
    def has(directory, tests):
        files = [p for p in (app / directory).rglob("*.kt") if not {"build", "jeka-output", ".jeka-work"} & set(p.relative_to(app).parts)]
        return any(("test" in str(p.relative_to(app / directory)).lower()) == tests for p in files)
    return [name for name, found in (("sources in core", has("core", False)), ("tests in core", has("core", True)),
                                     ("sources in split", has("split", False))) if not found]


def run(ui, apks, step, missing=(), patience=15):
    """Checks of a step, and of those before. `apks`: path of each APK, by application id."""
    app, checks = App(ui, patience), []

    def check(name, action):
        """The action returns None when all is well, else what is wrong."""
        try:
            wrong = action()
        except (Missing, RuntimeError, subprocess.SubprocessError) as e:
            wrong = str(e)
        checks.append({"name": name, "ok": wrong is None, "detail": wrong or ""})
        return wrong is None

    def find(label):
        # The lowest one: the title of the screen can have the name of the button
        node = app.until(lambda s: max((n for n in s if label in (plain(n.text), plain(n.desc))), key=lambda n: n.y, default=None))
        if not node:
            raise Missing(f"nothing on screen is named '{label}'")
        return node

    def write(label, text):
        ui.tap(find(label))
        if text:
            ui.type(text)

    def add(words, label, amount):
        write(words["label"], label)
        write(words["amount"], amount)
        ui.tap(find(words["add"]))

    def expenses(screen, words):
        rows = sorted((n for n in screen if plain(n.desc).startswith(words["delete"])), key=lambda n: n.y)
        texts = [n for n in screen if re.fullmatch(r"\d+[.,]\d\d €", plain(n.text))]
        amounts = [plain(n.text) for n in sorted(texts, key=lambda n: n.y)]
        return [(plain(n.desc)[len(words["delete"]):].strip(), a) for n, a in zip(rows, amounts)] if len(rows) == len(amounts) else None

    def shows(words, total, *expected):
        """The expenses, from top to bottom, and the total."""
        def right(screen):
            texts = {plain(n.text) for n in screen}
            return expenses(screen, words) == list(expected) and words["total"] + total in texts and all(e in texts for e, _ in expected)
        if app.until(right):
            return None
        return f"expected {list(expected)} and {words['total'] + total}; on screen: {[tuple(n[:2]) for n in ui.screen() if n.text or n.desc]}"

    def answers(words, amount, people, expected):
        ui.stop()
        ui.launch()
        write(words["amount"], amount)
        write(words["people"], people)
        ui.tap(find(words["split"]))
        if app.until(lambda s: any(plain(n.text) == expected for n in s)):
            return None
        return f"{amount} for {people}: expected '{expected}'; on screen: {[n.text for n in ui.screen() if n.text]}"

    if step >= 2:
        check("a shared module and a second application", lambda: f"missing: {', '.join(missing)}" if missing else None)
    ui.uninstall_all()

    def installs():
        for package, apk in apks.items():
            ui.use(package)
            ui.install(apk)
        for package in apks:
            ui.use(package)
            if not ui.installed():
                return f"{package} is not installed"
            if step >= 4:
                ui.allow_notifications()

    if not check("installed", installs):
        return checks
    ui.use(EXPENSES)
    en, fr = ENGLISH, FRENCH

    def starts():
        ui.launch()
        return shows(en, "0.00 €")

    def adds():
        add(en, "Bread", "2.1")
        add(en, "  Book ", "12.50")
        add(en, "Bus", "3")
        return shows(en, "17.60 €", ("Bus", "3.00 €"), ("Book", "12.50 €"), ("Bread", "2.10 €"))

    def ignores():
        for label, amount in (("Gum", ""), ("Gum", "0"), ("   ", "5")):
            ui.stop()  # the fields keep what was refused
            ui.launch()
            add(en, label, amount)
            time.sleep(min(1, patience))
        return shows(en, "17.60 €", ("Bus", "3.00 €"), ("Book", "12.50 €"), ("Bread", "2.10 €"))

    def deletes():
        ui.stop()
        ui.launch()
        ui.tap(find("Delete Book"))
        return shows(en, "5.10 €", ("Bus", "3.00 €"), ("Bread", "2.10 €"))

    def persists():
        ui.stop()
        ui.launch()
        return shows(en, "5.10 €", ("Bus", "3.00 €"), ("Bread", "2.10 €"))

    check("empty at first start", starts)
    check("expenses are added, the newest first, with an exact total", adds)
    check("what is not valid is ignored", ignores)
    check("an expense is deleted", deletes)
    check("the expenses are kept after a restart", persists)

    if step >= 3:
        def translated():
            ui.language("fr-FR")
            ui.stop()
            ui.launch()
            wrong = shows(fr, "5,10 €", ("Bus", "3,00 €"), ("Bread", "2,10 €"))
            if wrong:
                return wrong
            add(fr, "Cinema", "9,90")
            add(fr, "Tea", "1.5")
            return shows(fr, "16,50 €", ("Tea", "1,50 €"), ("Cinema", "9,90 €"), ("Bus", "3,00 €"), ("Bread", "2,10 €"))

        def english_again():
            ui.language("en-US")
            ui.stop()
            ui.launch()
            add(en, "Pen", "0,40")
            return shows(en, "16.90 €", ("Pen", "0.40 €"), ("Tea", "1.50 €"), ("Cinema", "9.90 €"), ("Bus", "3.00 €"), ("Bread", "2.10 €"))

        check("in French, with a comma", translated)
        check("in English again, with the expenses added in French", english_again)

    if step >= 4:
        def fresh():
            ui.clear()
            ui.allow_notifications()
            ui.launch()

        def silent():
            fresh()
            add(en, "Rent", "99.99")
            add(en, "Gum", "0.01")
            wrong = shows(en, "100.00 €", ("Gum", "0.01 €"), ("Rent", "99.99 €"))
            time.sleep(min(2, patience))
            return wrong or (f"notified: {ui.notifications()}" if ui.notifications() else None)

        def notified(words, total):
            end = time.time() + patience
            while True:
                found = [(plain(title), plain(text)) for title, text in ui.notifications()]
                if any(title == words["budget"] and total in text for title, text in found):
                    return None
                if time.time() >= end:
                    return f"expected '{words['budget']}' with {total}, found {found}"
                time.sleep(.5)

        def notifies():
            add(en, "Pen", "0.40")
            return notified(en, "100.40 €")

        def notifies_in_french():
            ui.clear()
            ui.allow_notifications()
            ui.language("fr-FR")
            ui.launch()
            add(fr, "Loyer", "120")
            return notified(fr, "120,00 €")

        check("no notification at exactly 100 €", silent)
        check("a notification over 100 €", notifies)
        check("the notification is in French too", notifies_in_french)
        ui.language("en-US")
    ui.stop()

    if step >= 2:
        ui.use(SPLIT)
        check("a bill is split, rounded up", lambda: answers(en, "10", "3", "Each pays 3.34 €") or answers(en, "9.90", "3", "Each pays 3.30 €"))
        check("what is not valid is told", lambda: answers(en, "10", "0", "Invalid") or answers(en, "abc", "2", "Invalid"))
        if step >= 3:
            def splits_in_french():
                ui.language("fr-FR")
                return answers(fr, "10,00", "3", "Chacun paie 3,34 €") or answers(fr, "10", "0", "Montant ou nombre invalide")
            check("a bill is split in French", splits_in_french)
        ui.stop()
    return checks
