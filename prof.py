import sys, re, subprocess; sys.path.insert(0, "android")
import build_times as b
p = b.Project("jeka"); p.run(b.JEKA)
for i in range(6):
    (b.body if i % 2 == 0 else b.screen)(p.root, i)
    c = b.JEKA + (" -ld" if i > 1 else "")
    s = p.run(c + " > out.txt 2>&1"); print(f"### {i} {s:.1f} s", flush=True)
    if i in (4,): print(re.sub(r"\x1b\[[0-9;]*[A-Za-z]", "", (p.root / "out.txt").read_text())[:7000])
b.test(p.root, 50); print(f"### test {p.run(b.JEKA + ' -ld > out.txt 2>&1'):.1f} s"); print(re.sub(r"\x1b\[[0-9;]*[A-Za-z]", "", (p.root / "out.txt").read_text())[:4000])
b.model(p.root, 60); print(f"### model {p.run(b.JEKA):.1f} s"); print(f"### clean {p.run(b.JEKA + ' --clean'):.1f} s")
print(subprocess.run("unzip -l jeka-output/*.apk | grep dex | head -80; ls -d jeka-output/android/*", shell=True, cwd=p.root, capture_output=True, text=True).stdout)
