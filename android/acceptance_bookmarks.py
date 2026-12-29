"""External acceptance test of the bookmarks application, on an Android emulator. The agent never sees it."""
import re
import subprocess
import time

from acceptance_android import App, Missing

APP = "com.example.bookmarks"
INVALID = "Invalid bookmark"


def device_tests(app):
    """Number of the instrumented tests of the project."""
    skipped = {"build", "jeka-output", ".jeka-work"}
    return sum(len(re.findall(r"^\s*@Test\b", p.read_text(encoding="utf-8"), re.M)) for p in app.rglob("*.kt")
               if "androidTest" in p.parts and not skipped & set(p.relative_to(app).parts))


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

    def restart():
        ui.stop()
        ui.launch()

    def write(field, text):
        app.press(field)
        ui.type(text)

    def save(title, address):
        write("Title", title)
        write("Address", address)
        app.press("Save")

    def titles(screen):
        return [n.desc[len("Delete "):] for n in sorted(screen, key=lambda n: n.y) if n.desc.startswith("Delete ")]

    def shows(*expected, texts=(), absent=()):
        def right(screen):
            seen = {n.text for n in screen}
            return titles(screen) == list(expected) and all(t in seen for t in (*expected, *texts)) and not any(t in seen for t in absent)
        if app.until(right):
            return None
        screen = ui.screen()
        return f"expected {list(expected)} with {list(texts)}, without {list(absent)}; on screen: {titles(screen)}, {[n.text for n in screen if n.text]}"

    def holds(title, address):
        """What the fields hold. The text of a field is its own, or that of a text it contains, on the same line."""
        def text(screen, field):
            node = next((n for n in screen if n.desc == field), None)
            if not node:
                return None
            near = [n for n in screen if n.text and n.text not in ("Title", "Address", "Search") and abs(n.y - node.y) < 60]
            return node.text if node.text and node.text != field else " ".join(n.text for n in near)
        if app.until(lambda s: (text(s, "Title"), text(s, "Address")) == (title, address)):
            return None
        screen = ui.screen()
        return f"expected {(title, address)} in the fields, found {(text(screen, 'Title'), text(screen, 'Address'))}"

    def installs():
        ui.uninstall()
        ui.install(apk)
        if not ui.installed():
            return f"the application id is not {APP}"
        ui.launch()
        return shows(absent=[INVALID])

    def saves():
        save("News", "https://news.example.com")
        wrong = shows("News", texts=["https://news.example.com"])
        save("  Maps ", " http://maps.example.com/city ")
        return wrong or shows("Maps", "News", texts=["http://maps.example.com/city"]) or holds("", "")

    def refuses():
        for title, address in (("Mail", "ftp://mail.example.com"), ("Mail", "https://"), ("Mail", "https://a b"), ("  ", "https://mail.example.com")):
            restart()
            save(title, address)
            wrong = shows("Maps", "News", texts=[INVALID])
            if wrong:
                return f"'{title}' '{address}': {wrong}"
        return None

    def valid_again():
        restart()
        save("Mail", "nothing")
        shows("Maps", "News", texts=[INVALID])
        restart()
        save("Mail", "https://mail.example.com")
        return shows("Mail", "Maps", "News", absent=[INVALID])

    def deletes():
        app.press("Delete Maps")
        return shows("Mail", "News")

    def persists():
        restart()
        return shows("Mail", "News")

    def shared():
        ui.stop()
        ui.share("Read https://blog.example.com/a?b=c later", "My blog")
        wrong = holds("My blog", "https://blog.example.com/a?b=c") or shows("Mail", "News")
        if wrong:
            return wrong
        app.press("Save")
        return shows("My blog", "Mail", "News", texts=["https://blog.example.com/a?b=c"])

    def shared_without_subject():
        ui.stop()
        ui.share("https://wiki.example.com")
        return holds("", "https://wiki.example.com") or shows("My blog", "Mail", "News")

    if on_device is not None:
        wanted = {1: 3, 2: 5, 3: 6, 4: 9}[step]
        check("the instrumented tests are there", lambda: None if on_device >= wanted else f"{on_device} tests, {wanted} asked for")
    if not check("installed, and empty at first start", installs):
        return checks
    check("bookmarks are saved, the newest first", saves)
    check("what is not valid is refused", refuses)
    check("a valid bookmark is saved after an invalid one", valid_again)
    check("a bookmark is deleted", deletes)
    check("the bookmarks are kept after a restart", persists)
    check("a shared text fills the fields", shared)
    check("a shared text without subject", shared_without_subject)

    if step >= 2:
        def searches():
            restart()
            write("Search", "MAIL")
            wrong = shows("Mail")
            restart()
            write("Search", "blog.EX")
            return wrong or shows("My blog")

        def favorites():
            restart()
            app.press("Favorite News")
            wrong = shows("News", "My blog", "Mail")
            app.press("Favorite Mail")
            wrong = wrong or shows("Mail", "News", "My blog")
            restart()
            return wrong or shows("Mail", "News", "My blog")

        def ordinary_again():
            app.press("Unfavorite Mail")
            return shows("News", "My blog", "Mail")

        check("the search filters on the title and the address", searches)
        check("the favorites come first, also after a restart", favorites)
        check("a favorite is ordinary again", ordinary_again)

    if step >= 3:
        def link():
            ui.stop()
            ui.open("bookmarks://add?title=Caf%C3%A9%20%26%20tea&url=https%3A%2F%2Ftea.example.com%2F%3Fa%3D1%26b%3D2")
            wrong = holds("Café & tea", "https://tea.example.com/?a=1&b=2") or shows("News", "My blog", "Mail")
            ui.stop()
            ui.open("bookmarks://add?url=https%3A%2F%2Ftea.example.com")
            return wrong or holds("", "https://tea.example.com")

        def same_address():
            restart()
            save("Post", "HTTPS://Mail.Example.com/")
            wrong = shows("News", "Post", "My blog")
            save("Daily", "https://news.example.com/")
            return wrong or shows("Daily", "Post", "My blog")

        def other_address():
            save("Path", "https://mail.example.com/A")
            wrong = shows("Daily", "Path", "Post", "My blog")
            save("path", "https://mail.example.com/a")
            wrong = wrong or shows("Daily", "path", "Path", "Post", "My blog")
            app.press("Delete path")
            app.until(lambda s: "path" not in titles(s))
            app.press("Delete Path")
            return wrong or shows("Daily", "Post", "My blog")

        check("a link fills the fields", link)
        check("an address is saved once", same_address)
        check("the case of the path matters", other_address)

    if step >= 4:
        def turned():
            restart()
            write("Title", "Half")
            write("Address", "https://half")
            write("Search", "post")
            shows("Post")
            ui.rotate(True)
            try:
                time.sleep(min(2, patience))
            finally:
                ui.rotate(False)
            time.sleep(min(2, patience))
            return holds("Half", "https://half") or shows("Post")

        def shared_while_open():
            restart()
            shows("Daily", "Post", "My blog")
            ui.share("https://one.example.com", "One")
            wrong = holds("One", "https://one.example.com")
            ui.share("See https://two.example.com", "Two")
            return wrong or holds("Two", "https://two.example.com")

        def undone():
            restart()
            app.press("Delete Post")
            app.press("Undo")  # at once: reading the screen takes some of the five seconds
            wrong = shows("Daily", "Post", "My blog")
            app.press("Delete Daily")
            app.press("Undo")
            wrong = wrong or shows("Daily", "Post", "My blog")
            restart()
            return wrong or shows("Daily", "Post", "My blog")

        def really_deleted():
            app.press("Delete Post")
            shows("Daily", "My blog")
            restart()
            return shows("Daily", "My blog")

        check("what is typed survives a rotation", turned)
        check("a text shared while the application is open", shared_while_open)
        check("a deletion is undone, at the same place", undone)
        check("a deletion that is not undone is kept", really_deleted)

    if previous:
        def updates():
            ui.uninstall()
            ui.install(previous)
            ui.launch()
            save("Old", "https://old.example.com")
            save("Older", "https://older.example.com")
            shows("Older", "Old")
            if step >= 3:
                app.press("Favorite Old")
                shows("Old", "Older")
            ui.stop()
            ui.install(apk)
            ui.launch()
            return shows(*(("Old", "Older") if step >= 3 else ("Older", "Old")), texts=["https://old.example.com"])
        check("an update keeps the bookmarks", updates)
    return checks
