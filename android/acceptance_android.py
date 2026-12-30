"""External acceptance test of the notes application, on an Android emulator driven with adb. The agent never sees it."""
import collections
import os
import pathlib
import re
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET
import zipfile

APP = "com.example.notes"
IMAGE = "system-images;android-34;default;x86_64"
Node = collections.namedtuple("Node", "text desc kind x y")


def nodes(xml):
    """Nodes of a uiautomator dump, with their center."""
    found = []
    for n in ET.fromstring(xml).iter("node"):
        x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", n.get("bounds")))
        found.append(Node(n.get("text", ""), n.get("content-desc", ""), n.get("class", ""), (x1 + x2) // 2, (y1 + y2) // 2))
    return found


class Device:
    """An emulator of the host, started for one acceptance test: it doesn't take CPU from the agent."""

    def __init__(self, log):
        self.home = pathlib.Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
        self.serial, self.log, self.app = "emulator-5580", log, APP
        # avdmanager and the emulator don't agree on the default place when XDG_CONFIG_HOME is set, as on GitHub runners
        self.avds = pathlib.Path(tempfile.gettempdir(), "agentbench-avd")
        self.avds.mkdir(exist_ok=True)
        self.env = {**os.environ, "ANDROID_AVD_HOME": str(self.avds)}

    def __enter__(self):
        avd = "agentbench"
        tools = self.home / "cmdline-tools/latest/bin/avdmanager"
        subprocess.run([tools, "create", "avd", "--force", "-n", avd, "-k", IMAGE, "-d", "pixel_6"], input="no\n", text=True,
                       check=True, capture_output=True, env=self.env)
        # The default one is larger than what is left on a GitHub runner
        config = self.avds / f"{avd}.avd/config.ini"
        lines = [x for x in config.read_text(encoding="utf-8").splitlines() if not re.match(r"disk\.dataPartition\.size|hw\.keyboard\s*=", x)]
        config.write_text("\n".join([*lines, "disk.dataPartition.size=2G", "hw.keyboard=yes"]) + "\n", encoding="utf-8")
        self.out = open(self.log, "w", encoding="utf-8")
        # With a hardware keyboard, the one on screen doesn't cover the application
        self.process = subprocess.Popen(
            [self.home / "emulator/emulator", "-avd", avd, "-port", "5580", "-no-window", "-no-audio", "-no-boot-anim",
             "-no-snapshot", "-wipe-data", "-gpu", "swiftshader_indirect", "-prop", "qemu.hw.mainkeys=0"],
            stdout=self.out, stderr=subprocess.STDOUT, env=self.env)
        try:
            for _ in range(150):
                if self.process.poll() is not None:
                    raise RuntimeError("the emulator of the acceptance test stopped:\n" +
                                       pathlib.Path(self.log).read_text(encoding="utf-8", errors="replace")[-3000:])
                if self.adb("shell", "getprop", "sys.boot_completed", check=False).strip() == "1":
                    break
                time.sleep(2)
            else:
                raise RuntimeError("the emulator of the acceptance test did not boot")
            for name in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
                self.adb("shell", "settings", "put", "global", name, "0")
            self.adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
            self.adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
            self.adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")  # "System UI isn't responding"
            self.adb("shell", "wm", "dismiss-keyguard")
            # The network comes some seconds after the boot, and the default one can then change from the mobile network to the Wi-Fi: an
            # application started at that moment would tell it has no connection
            steady = 0
            for _ in range(90):
                state = self.adb("shell", "dumpsys", "connectivity", check=False)
                default = re.search(r"Active default network: (\d+)", state)
                wifi = default and re.search(rf"NetworkAgentInfo\{{network\{{{default[1]}\}}[^\n]*?ni\{{WIFI", state)
                steady = steady + 1 if wifi else 0
                if steady >= 5:
                    return self
                time.sleep(1)
            raise RuntimeError("the emulator of the acceptance test has no network")
        except BaseException:
            self.__exit__()
            raise

    def __exit__(self, *_):
        self.adb("emu", "kill", check=False)
        try:
            self.process.wait(30)
        except subprocess.TimeoutExpired:
            self.process.kill()
            self.process.wait()
        self.out.close()

    def adb(self, *args, check=True):
        r = subprocess.run([self.home / "platform-tools/adb", "-s", self.serial, *map(str, args)], capture_output=True,
                           text=True, encoding="utf-8", errors="replace", timeout=180)
        if check and r.returncode:
            raise RuntimeError(f"adb {' '.join(map(str, args[:3]))}: {(r.stderr or r.stdout).strip()[-500:]}")
        return r.stdout

    def use(self, app):
        """The application that the next calls are about."""
        self.app = app

    def uninstall(self):
        self.adb("uninstall", self.app, check=False)

    def uninstall_all(self):
        for line in self.adb("shell", "pm", "list", "packages", "com.example.").split():
            self.adb("uninstall", line.removeprefix("package:"), check=False)

    def install(self, apk):
        self.adb("install", "-r", "-t", apk)

    def installed(self):
        return f"package:{self.app}" in self.adb("shell", "pm", "list", "packages", self.app).split()

    def back(self):
        self.adb("shell", "input", "keyevent", "BACK")

    def share(self, text, subject=None):
        """What the share sheet of another application sends, to the application itself."""
        extras = ["--es", "android.intent.extra.TEXT", f"'{text}'"] + (["--es", "android.intent.extra.SUBJECT", f"'{subject}'"] if subject else [])
        self.adb("shell", "am", "start", "-W", "-a", "android.intent.action.SEND", "-t", "text/plain", *extras, "-p", self.app)

    def open(self, link):
        self.adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-c", "android.intent.category.BROWSABLE", "-d", f"'{link}'",
                 "-p", self.app)

    def clear(self):
        """As just installed: no data, and no permission."""
        self.stop()
        time.sleep(2)
        self.adb("shell", "pm", "clear", self.app)
        time.sleep(4)  # started before the system is done, it stays on its splash screen

    def allow_notifications(self):
        self.adb("shell", "pm", "grant", self.app, "android.permission.POST_NOTIFICATIONS", check=False)  # fails if it asks for none

    def language(self, tag):
        self.adb("shell", "cmd", "locale", "set-app-locales", self.app, "--user", "0", "--locales", tag)
        time.sleep(4)

    def notifications(self):
        """Title and text of the notifications that the application shows."""
        found = []
        for record in self.adb("shell", "dumpsys", "notification", "--noredact").split("NotificationRecord(")[1:]:
            if f"pkg={self.app} " in record:
                texts = [re.search(rf"android\.{key}=\w+ \((.*)\)", record) for key in ("title", "text")]
                found.append(tuple(t[1] if t else "" for t in texts))
        return found

    def launch(self):
        self.adb("shell", "monkey", "-p", self.app, "-c", "android.intent.category.LAUNCHER", "1")
        time.sleep(2)

    def stop(self):
        self.adb("shell", "am", "force-stop", self.app)

    def reclaim(self):
        """As Android does when it lacks memory: the process stops in the background, its saved state is kept."""
        self.adb("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(4)
        before = self.adb("shell", "pidof", self.app, check=False).strip()
        self.adb("shell", "am", "kill", self.app)
        time.sleep(1)
        if not before or self.adb("shell", "pidof", self.app, check=False).strip() == before:
            raise RuntimeError("the process of the application could not be stopped in the background")

    def rotate(self, landscape):
        self.adb("shell", "settings", "put", "system", "user_rotation", int(landscape))
        time.sleep(3)

    def screen(self):
        for _ in range(20):
            self.adb("shell", "rm", "-f", "/sdcard/ui.xml")
            self.adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
            xml = self.adb("shell", "cat", "/sdcard/ui.xml", check=False)
            if "<hierarchy" in xml:
                return nodes(xml[xml.index("<"):])
            time.sleep(2)
        focus = re.search(r"mCurrentFocus=(.*)", self.adb("shell", "dumpsys", "window", check=False))
        raise Unreadable(f"the screen could not be read, focus: {focus and focus[1]}")

    def tap(self, node):
        self.adb("shell", "input", "tap", node.x, node.y)

    def type(self, text):
        self.adb("shell", "input", "text", "'" + text.replace(" ", "%s") + "'")


# In the crash log: the emulator is at fault, as an application can't crash the system by being installed or used
SYSTEM_CRASH = "FATAL EXCEPTION IN SYSTEM PROCESS"


class Unreadable(Exception):
    """The screen can't be read: the emulator is at fault, not the application."""


class Missing(Exception):
    pass


class App:
    """The application, as a user sees it. Waits for what it looks for."""

    def __init__(self, ui, patience=10):
        self.ui, self.patience = ui, patience

    def until(self, get):
        end = time.time() + self.patience
        while True:
            found = get(self.ui.screen())
            if found or time.time() >= end:
                return found
            time.sleep(min(.5, self.patience))

    def find(self, label):
        node = self.until(lambda s: next((n for n in s if label in (n.text, n.desc)), None))
        if not node:
            raise Missing(f"nothing on screen is named '{label}'")
        return node

    def field(self):
        def get(s):
            edits = [n for n in s if n.kind.endswith("EditText")]
            return next((n for n in edits if n.desc == "New note"), None) or next((n for n in s if n.desc == "New note"), None)
        node = self.until(get)
        if not node:
            raise Missing("no text field described 'New note'")
        return node

    def press(self, label):
        self.ui.tap(self.find(label))

    def write(self, text):
        self.ui.tap(self.field())
        self.ui.type(text)

    def add(self, text):
        self.write(text)
        self.press("Add")

    def notes(self, expected):
        """The notes from top to bottom, once they are the expected ones, or when the patience is over."""
        def read(s):
            deletes = [n for n in s if n.desc.startswith("Delete ")]
            return [n.desc[len("Delete "):] for n in sorted(deletes, key=lambda n: n.y)]
        self.until(lambda s: read(s) == expected)
        found = read(self.ui.screen())
        shown = {n.text for n in self.ui.screen()}
        return found if all(t in shown for t in found) else [f"{t} (text not shown)" for t in found]

    def restart(self):
        self.ui.stop()
        self.ui.launch()


def run(ui, apk, step, previous=None, patience=10):
    """Checks of a step and of the ones before it. `previous` is the APK of the step before."""
    app, checks = App(ui, patience), []

    def check(name, action):
        """The action returns None when all is well, else what is wrong."""
        try:
            wrong = action()
        except (Missing, RuntimeError, subprocess.TimeoutExpired) as e:
            wrong = str(e)
        checks.append({"name": name, "ok": wrong is None, "detail": wrong or ""})
        return wrong is None

    def shows(*expected):
        found = app.notes(list(expected))
        return None if found == list(expected) else f"expected {list(expected)}, found {found}"

    def installs():
        ui.uninstall()
        ui.install(apk)
        if not ui.installed():
            return f"the application id is not {APP}"
        ui.launch()
        app.field()
        app.find("Add")

    def adds():
        for t in ("Milk", "apples", "  Bread "):
            app.add(t)
        return shows("Bread", "apples", "Milk")

    def empties():
        shown = [n for n in ui.screen() if "Bread" in n.text]  # the note, and the field if it keeps it
        return "the field keeps the text" if len(shown) > 1 else None

    def ignores_blank():
        app.add("   ")
        time.sleep(min(1, patience))
        return shows("Bread", "apples", "Milk")

    def deletes():
        app.press("Delete apples")
        return shows("Bread", "Milk")

    def persists():
        app.restart()
        return shows("Bread", "Milk")

    if not check("the application is installed and starts", installs):
        return checks
    check("notes are added, trimmed, the newest first", adds)
    check("the field is emptied", empties)
    check("a blank note is ignored", ignores_blank)
    check("a note is deleted", deletes)
    check("notes are kept after a restart", persists)

    if step >= 2:
        def pins():
            app.press("Pin Milk")
            return shows("Milk", "Bread")

        def unpins():
            app.press("Unpin Milk")
            return shows("Bread", "Milk")

        def stays_pinned():
            app.press("Pin Milk")
            shows("Milk", "Bread")
            app.restart()
            return shows("Milk", "Bread")

        check("a pinned note comes first", pins)
        check("a note is unpinned", unpins)
        check("a note stays pinned after a restart", stays_pinned)

    if step >= 3:
        def sorts():
            app.add("apples")
            wrong = shows("Milk", "apples", "Bread")
            app.press("Sort: newest")
            app.find("Sort: A-Z")
            app.add("Cake")
            return wrong or shows("Milk", "apples", "Bread", "Cake")

        def stays_sorted():
            app.restart()
            app.find("Sort: A-Z")
            return shows("Milk", "apples", "Bread", "Cake")

        def newest_again():
            app.press("Sort: A-Z")
            app.find("Sort: newest")
            return shows("Milk", "Cake", "apples", "Bread")

        check("notes are sorted A-Z ignoring case, pinned first", sorts)
        check("the order is kept after a restart", stays_sorted)
        check("back to the newest first", newest_again)

    if step >= 4:
        def draft():
            # Anywhere on screen: the text and the description of a field may be on two nodes. No note has this name.
            if app.until(lambda s: any("Eggs" in n.text for n in s)):
                return None
            return f"the text is lost; on screen: {[tuple(n[:3]) for n in ui.screen() if n.text or n.desc]}"

        def rotates():
            app.write("Eggs")
            wrong = draft()
            if wrong:
                return "before the rotation: " + wrong
            ui.rotate(True)
            try:
                return draft()
            finally:
                ui.rotate(False)

        def reclaims():
            if draft():
                app.write("Eggs")
            ui.reclaim()
            ui.launch()
            return draft()

        check("the draft is kept when the phone is rotated", rotates)
        check("the draft is kept when the process is reclaimed", reclaims)

    if previous:  # last: it starts again from an empty application
        def upgrades():
            ui.uninstall()
            ui.install(previous)
            ui.launch()
            app.add("Old")
            wrong = shows("Old")
            if wrong:
                return "before the update: " + wrong
            ui.stop()
            ui.install(apk)
            ui.launch()
            return shows("Old")

        check("the notes of the version before are kept by the update", upgrades)
    return checks


def apks(app):
    """Debug APKs, most recent first."""
    found = []
    for path in app.rglob("*.apk"):
        if path.is_symlink() or re.search(r"release|unsigned|androidtest|-test", path.name, re.I):
            continue
        try:
            with zipfile.ZipFile(path) as z:
                if {"AndroidManifest.xml", "classes.dex"} <= set(z.namelist()):
                    found.append(path)
        except (zipfile.BadZipFile, OSError):
            continue
    return sorted(found, key=lambda p: p.stat().st_mtime, reverse=True)
