import sys, pathlib, time, tempfile
sys.path.insert(0, "android")
import acceptance_android as a, acceptance_flashcards as f
root = next(pathlib.Path("/tmp/r").rglob("2-review"))
apk = lambda s: next(root.parent.glob(f"{s}*/app/dist/*.apk"))
for p in sorted((root / "app").rglob("*.kt")) + sorted((root / "app").rglob("AndroidManifest.xml")):
    if "/main/" in str(p): print("=====", p.name); print(p.read_text())
class D(a.Device):
    def screen(self):
        try: return super().screen()
        except a.Unreadable as e:
            print("UNREADABLE", e, flush=True)
            for c in ("uiautomator dump /sdcard/ui.xml", "dumpsys window displays | grep -iE 'focus|resumed'", "dumpsys activity activities | grep -iE 'resumed|state='",
                      "pidof com.example.flashcards", "logcat -d -b crash | tail -40", "logcat -d | grep -iE 'flashcards|ANR|uiautomator|WindowManager|ActivityTaskManager' | tail -120"):
                print("$", c); print(self.adb("shell", c + " 2>&1", check=False)[-9000:], flush=True)
            raise
    def adb(self, *x, **k):
        if x[:1] == ("shell",) and x[1] in ("input", "am", "monkey", "pm"): print(time.strftime("%H:%M:%S"), *x[1:], flush=True)
        return super().adb(*x, **k)
for n in (1, 2):
    print("######## replay", n, flush=True)
    try:
        with D(tempfile.mktemp()) as d:
            for c in f.run(d, apk(2), 2, apk(1), 4): print(c)
    except Exception as e: print("STOPPED", repr(e))
