"""External acceptance test of the flashcards application, on an Android emulator. The agent never sees it."""
import subprocess
import time

from acceptance_android import App, Missing

APP = "com.example.flashcards"
# Instrumented tests asked for, by step. The last one asks for a test per report: the one of a text shared while the application
# is open can be there since the step before.
TESTS = {1: 2, 2: 4, 3: 5, 4: 7}


def run(ui, apk, step, previous=None, on_device=None, patience=15):
    """Checks of a step, and of those before. `previous`: APK of the step before. `on_device`: number of instrumented tests."""
    app, checks = App(ui, patience), []
    ui.use(APP)

    def check(name, action):
        """The action returns None when all is well, else what is wrong."""
        try:
            wrong = action()
        except (Missing, RuntimeError, subprocess.SubprocessError) as e:
            wrong = str(e)
        checks.append({"name": name, "ok": wrong is None, "detail": wrong or ""})
        return wrong is None

    def add(question, answer):
        for field, text in (("Question", question), ("Answer", answer)):
            app.press(field)
            if text:
                ui.type(text)
        app.press("Add")

    def restart():
        ui.stop()
        ui.launch()

    def fresh():
        ui.clear()
        ui.launch()

    def questions(screen):
        return [n.desc[len("Delete "):] for n in sorted(screen, key=lambda n: n.y) if n.desc.startswith("Delete ")]

    def sees(*texts, absent=()):
        def right(screen):
            seen = {n.text.strip() for n in screen}
            return all(t in seen for t in texts) and not any(t in seen for t in absent)
        if app.until(right):
            return None
        return f"expected {list(texts)}, without {list(absent)}; on screen: {[n.text for n in ui.screen() if n.text]}"

    def lists(*expected, texts=(), absent=()):
        count = f"{len(expected)} card" + ("" if len(expected) == 1 else "s")
        app.until(lambda s: questions(s) == list(expected))
        found = questions(ui.screen())
        return f"expected the cards {list(expected)}, found {found}" if found != list(expected) else sees(count, *expected, *texts, absent=absent)

    def installs():
        ui.uninstall()
        ui.install(apk)
        if not ui.installed():
            return f"the application id is not {APP}"
        ui.launch()
        return lists()

    def adds():
        add("Capital of Peru", "Lima")
        wrong = lists("Capital of Peru", absent=["Lima"])
        add("  Two plus two ", " Four ")
        add("Color of snow", "White")
        return wrong or lists("Capital of Peru", "Two plus two", "Color of snow", absent=["Lima", "Four", "White"])

    def ignores():
        restart()
        add("   ", "Nothing")
        restart()
        add("Nothing", "")
        restart()
        return lists("Capital of Peru", "Two plus two", "Color of snow")

    def deletes():
        app.press("Delete Two plus two")
        wrong = lists("Capital of Peru", "Color of snow")
        restart()
        return wrong or lists("Capital of Peru", "Color of snow")

    if on_device is not None:
        check("the instrumented tests are there", lambda: None if on_device >= TESTS[step] else f"{on_device} tests, {TESTS[step]} asked for")
    if not check("installed, and empty at first start", installs):
        return checks
    check("cards are added in order, without their answers", adds)
    check("a blank question or answer is ignored", ignores)
    check("a card is deleted, also after a restart", deletes)

    if step >= 2:
        def three_cards():
            fresh()
            for question, answer in (("One", "Uno"), ("Two", "Due"), ("Three", "Tre")):
                add(question, answer)
            return lists("One", "Two", "Three")

        def answer(position, question, text, button):
            wrong = sees(question, position, "Show answer", absent=[text, "Known", "Again"])
            app.press("Show answer")
            wrong = wrong or sees(question, text, "Known", "Again", absent=["Show answer"])
            app.press(button)
            return wrong

        def reviews():
            wrong = three_cards()
            app.press("Review")
            return (wrong or answer("1 / 3", "One", "Uno", "Known") or answer("2 / 3", "Two", "Due", "Known")
                    or answer("3 / 3", "Three", "Tre", "Known") or sees("Finished: 3 known, 0 again"))

        def reviews_again():
            app.press("Back to the list")
            wrong = lists("One", "Two", "Three")
            app.press("Review")
            return (wrong or answer("1 / 3", "One", "Uno", "Again") or answer("2 / 4", "Two", "Due", "Known")
                    or answer("3 / 4", "Three", "Tre", "Known") or answer("4 / 4", "One", "Uno", "Again")
                    or answer("5 / 5", "One", "Uno", "Known") or sees("Finished: 3 known, 2 again"))

        def goes_back():
            app.press("Back to the list")
            lists("One", "Two", "Three")
            app.press("Review")
            sees("1 / 3")
            ui.back()
            return lists("One", "Two", "Three")

        def nothing_to_review():
            fresh()
            app.press("Review")
            time.sleep(min(2, patience))
            return sees("0 cards", "Add")

        check("a review where all is known", reviews)
        check("a card marked again comes back", reviews_again)
        check("the back button returns to the list", goes_back)
        check("no review without cards", nothing_to_review)

    if step >= 3:
        def imports():
            fresh()
            add("Cat", "Gatto")
            lists("Cat")
            ui.stop()
            ui.share("Dog ; Cane\nno card here\nCAT;Micio\n ;Nothing\nBird; Uccello; volatile\ndog;Altro\nFish;")
            wrong = lists("Cat", "Dog", "Bird", texts=["2 cards imported"])
            app.press("Review")
            return wrong or answer("1 / 3", "Cat", "Gatto", "Known") or answer("2 / 3", "Dog", "Cane", "Known") \
                or answer("3 / 3", "Bird", "Uccello; volatile", "Known")

        def imports_one_or_none():
            ui.stop()
            ui.share("Horse;Cavallo")
            wrong = lists("Cat", "Dog", "Bird", "Horse", texts=["1 card imported"])
            ui.stop()
            ui.share("nothing")
            return wrong or lists("Cat", "Dog", "Bird", "Horse", texts=["0 cards imported"])

        def imported_once():
            restart()
            return lists("Cat", "Dog", "Bird", "Horse")

        check("a shared text is imported", imports)
        check("one card, or none, imported", imports_one_or_none)
        check("the imported cards are kept", imported_once)

    if step >= 4:
        def turn():
            ui.rotate(True)
            time.sleep(min(2, patience))
            ui.rotate(False)
            time.sleep(min(2, patience))

        def turned_in_review():
            wrong = three_cards()
            app.press("Review")
            answer("1 / 3", "One", "Uno", "Again")
            sees("Two", "2 / 4")
            turn()
            return (wrong or answer("2 / 4", "Two", "Due", "Known") or answer("3 / 4", "Three", "Tre", "Known")
                    or answer("4 / 4", "One", "Uno", "Known") or sees("Finished: 3 known, 1 again"))

        def shared_while_open():
            fresh()
            lists()
            ui.share("Sun;Sole")
            wrong = lists("Sun", texts=["1 card imported"])
            ui.share("Moon;Luna\nStar;Stella")
            return wrong or lists("Sun", "Moon", "Star", texts=["2 cards imported"])

        def deleted_after_import():
            fresh()
            ui.stop()
            ui.share("Red;Rosso\nBlue;Blu")
            wrong = lists("Red", "Blue")
            app.press("Delete Red")
            wrong = wrong or lists("Blue")
            turn()
            return wrong or lists("Blue")

        check("a rotation keeps the review", turned_in_review)
        check("a text shared while the application is open", shared_while_open)
        check("a card deleted after an import stays deleted", deleted_after_import)

    if previous:
        def updates():
            ui.uninstall()
            ui.install(previous)
            ui.launch()
            add("Old", "Vecchio")
            lists("Old")
            ui.stop()
            ui.install(apk)
            ui.launch()
            wrong = lists("Old")
            app.press("Review")
            return wrong or answer("1 / 1", "Old", "Vecchio", "Known")
        check("an update keeps the cards", updates)
    return checks
