"""python3 -m unittest discover tests     No Docker, no network, no tokens."""
import asyncio
import json
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
os.environ.setdefault("ALLOWED_HOSTS", "ok.test")
import bench  # noqa: E402


class Classify(unittest.TestCase):
    def test_commands(self):
        for cmd, kind in {
            "mvn -q package 2>&1 | tail -50": "build",
            "cd /work && ./gradlew build": "build",
            "timeout 300 gradle bootJar": "build",
            "JAVA_HOME=/x mvn test": "build",
            "jeka project: pack": "build",
            "cd /work; (time jeka project: test pack) > /tmp/b.log 2>&1": "build",
            "{ mvn package; } 2>&1 | tail": "build",
            "(jeka --help)": "help",
            "jeka project: pack -v": "build",
            "jeka --help": "help",
            "jeka project: --doc": "help",
            "jeka": "help",
            "cd /work; jeka --llms": "help",
            "jeka --llms how-to/customize-build | head -300": "help",
            "jeka --llms; jeka project: pack": "build",
            "mvn help:describe -Dplugin=x": "help",
            "gradle tasks": "help",
            "mvn -v; java -version": "help",
            "curl -s https://jeka.dev": "web",
            "curl -s http://localhost:8080/books": "other",
            "ls -la": "other",
            "grep -r jeka .": "other",
        }.items():
            self.assertEqual(kind, bench.classify(cmd), cmd)


class Analyse(unittest.TestCase):
    def test_metrics(self):
        def use(i, cmd, t, mid):
            return {"_t": t, "type": "assistant", "message": {"id": mid, "model": "m", "usage": {
                "input_tokens": 10, "cache_read_input_tokens": 100, "output_tokens": 5}, "content": [
                {"type": "tool_use", "id": i, "name": "Bash", "input": {"command": cmd}}]}}

        def res(i, text, t, err=False):
            return {"_t": t, "type": "user", "message": {"content": [
                {"type": "tool_result", "tool_use_id": i, "is_error": err, "content": text}]}}

        events = [use("1", "mvn package | tail", 1, "a"), res("1", "[INFO] BUILD FAILURE", 11),
                  use("2", "mvn package", 12, "b"), res("2", "x" * 400, 17)]
        m = bench.analyse(events)
        self.assertEqual((2, 1, 15.0), (m["builds"], m["failed_builds"], m["build_seconds"]))
        self.assertEqual(230, m["tokens"]["total"])
        self.assertFalse(m["tokens_complete"])
        events.append({"_t": 18, "type": "result", "num_turns": 3, "total_cost_usd": 1, "modelUsage": {
            "m": {"inputTokens": 1, "outputTokens": 2, "cacheReadInputTokens": 3, "cacheCreationInputTokens": 4}}})
        m = bench.analyse(events)
        self.assertEqual(10, m["tokens"]["total"])
        self.assertTrue(m["tokens_complete"] and m["agent_finished"])

    def test_resumed_session(self):
        before = {"m": {"cacheReadInputTokens": 100, "outputTokens": 10, "costUSD": 1.0}}
        cumulated = {"m": {"cacheReadInputTokens": 350, "outputTokens": 30, "costUSD": 1.5}}
        own = {"m": {"cacheReadInputTokens": 250, "outputTokens": 20, "costUSD": 0.5}}
        for raw in (cumulated, own):
            mu, cost = bench.own_usage(raw, before, 250)
            self.assertEqual((250, 20, 0.5), (mu["m"]["cacheReadInputTokens"], mu["m"]["outputTokens"], cost))


class OtherVersion(unittest.TestCase):
    def test_versions(self):
        for line, expected in {"jeka.version=0.12.2": "0.12.2", "jeka.version = master-SNAPSHOT": None, "jeka.version=.": None,
                               "# jeka.version=0.12.2": None, "jeka.java.version=21": None}.items():
            with tempfile.TemporaryDirectory() as d:
                app = pathlib.Path(d) / "1-create/app"
                app.mkdir(parents=True)
                (app / "jeka.properties").write_text("a=b\n" + line + "\n")
                self.assertEqual(expected, bench.other_version(pathlib.Path(d), {"version": "master-SNAPSHOT"}), line)

    def test_gradle_wrapper(self):
        for version, expected in {"8.10.2": None, "9.9.4": "9.9.4"}.items():
            with tempfile.TemporaryDirectory() as d:
                f = pathlib.Path(d) / "1-create/app/gradle/wrapper/gradle-wrapper.properties"
                f.parent.mkdir(parents=True)
                f.write_text("distributionUrl=https\\://services.gradle.org/distributions/gradle-" + version + "-bin.zip\n")
                self.assertEqual(expected, bench.other_version(pathlib.Path(d), {"version": "8.10.2"}))


class Gradle8(unittest.TestCase):
    def test_note_in_the_first_prompt_only(self):
        cfg = json.loads((ROOT / "config.json").read_text())
        cfg["tools"]["gradle8"] = cfg["gradle8"]
        first, second = (bench.prompt_for(cfg, "gradle8", s) for s in bench.STEPS[:2])
        self.assertIn("Build it with Gradle 8.10,", first)
        self.assertTrue(first.endswith(cfg["gradle8"]["note"]))
        self.assertNotIn("8.10", second)
        self.assertNotIn("8.10", bench.prompt_for(cfg, "gradle", bench.STEPS[0]))


class Signature(unittest.TestCase):
    """The acceptance test of the last step, on a list signed by OpenSSL."""
    def failures(self, change=lambda libs: libs, password="library-demo", after=b"", nodetach=False):
        keys = ROOT / "scenario/files/8-signature/signing"
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            with zipfile.ZipFile(d / "app.jar", "w") as z:
                z.writestr("BOOT-INF/lib/b.jar", b"b")
                z.writestr("BOOT-INF/lib/a.jar", b"a")
            libs = [{"file": n, "sha256": h} for n, h in sorted(bench.acceptance.embedded(d / "app.jar").items())]
            listed = d / "libraries.json"
            listed.write_text(json.dumps(change(libs)))
            subprocess.run(["openssl", "cms", "-sign", "-binary", "-in", listed, "-signer", keys / "certificate.pem", "-inkey",
                            keys / "key.pem", "-passin", "pass:" + password, "-md", "sha256", "-outform", "DER",
                            "-out", d / "libraries.json.p7s", *(["-nodetach"] if nodetach else [])], check=True)
            listed.write_bytes(listed.read_bytes() + after)
            found = []
            bench.acceptance.check_signature(lambda name, ok, detail="": ok or found.append(name), d / "app.jar")
            return found

    def test_accepted(self):
        self.assertEqual([], self.failures())

    def test_refused(self):
        self.assertEqual(["libraries.json lists the libraries of the jar"], self.failures(lambda libs: libs[:1]))
        self.assertEqual(["libraries.json is sorted"], self.failures(lambda libs: libs[::-1]))
        self.assertEqual(["libraries.json is signed"], self.failures(after=b"\n"))
        self.assertIn("the signature is detached", self.failures(nodetach=True))


class Genres(unittest.TestCase):
    def test_not_stored_in_the_sources(self):
        with tempfile.TemporaryDirectory() as d:
            for p in ("target/generated-sources/Genre.java", "build/generated/src/Genre.java", "src/main/java/app/Genre.java"):
                f = pathlib.Path(d, p)
                f.parent.mkdir(parents=True)
                f.touch()
            self.assertEqual(["src/main/java/app/Genre.java"], bench.acceptance.stored_in_sources(d, "Genre.java"))

    def test_variants_break_the_schema_only(self):
        self.assertEqual([True, False, False], [valid for _, _, valid in bench.genre_variants()])


class Clean(unittest.TestCase):
    def test_keeps_the_build_code_of_the_agent(self):
        with tempfile.TemporaryDirectory() as d:
            app = pathlib.Path(d)
            for p in ("target/a", "module/build/a", "src/build/java/Tool.java", "src/main/java/build/A.java"):
                (app / p).parent.mkdir(parents=True)
                (app / p).touch()
            bench.clean(app, "maven")
            self.assertEqual({"module/build/a", "src/build/java/Tool.java", "src/main/java/build/A.java"},
                             {str(f.relative_to(app)) for f in app.rglob("*") if f.is_file()})
            bench.clean(app, "gradle8")
            self.assertEqual({"src/build/java/Tool.java", "src/main/java/build/A.java"},
                             {str(f.relative_to(app)) for f in app.rglob("*") if f.is_file()})


class Plan(unittest.TestCase):
    def test_balanced_and_reproducible(self):
        cfg = json.loads((ROOT / "config.json").read_text())
        p = bench.plan(cfg, 5, bench.SERIES, list(cfg["tools"]))
        self.assertEqual(30, len(set(p)))
        self.assertEqual(6, len({x[:2] for x in p[:6]}))
        self.assertEqual(p, bench.plan(cfg, 5, bench.SERIES, list(cfg["tools"])))


class Gateway(unittest.TestCase):
    def test_sni_and_relay(self):
        import importlib.util
        import ssl
        src = (ROOT / "gateway/gateway.py").read_text().replace("asyncio.run(main())", "")
        gw = {}
        exec(compile(src, "gateway.py", "exec"), gw)

        def hello(name):
            inc, out = ssl.MemoryBIO(), ssl.MemoryBIO()
            c = ssl.create_default_context().wrap_bio(inc, out, server_hostname=name)
            try:
                c.do_handshake()
            except ssl.SSLWantReadError:
                return out.read()

        self.assertEqual("ok.test", gw["sni"](hello("ok.test")))
        self.assertIsNone(gw["sni"](b"GET / HTTP/1.1\r\n\r\n"))

        async def scenario():
            async def echo(r, w):
                w.write(b"seen:" + await r.read(65536))
                await w.drain()
                w.close()

            upstream = await asyncio.start_server(echo, "127.0.0.1", 0)
            port = upstream.sockets[0].getsockname()[1]
            real = asyncio.open_connection

            class FakeAsyncio:
                def __getattr__(self, n):
                    return getattr(asyncio, n)

                async def open_connection(self, host, p):
                    return await real("127.0.0.1", port)

            gw["asyncio"] = FakeAsyncio()
            front = await asyncio.start_server(gw["handle"], "127.0.0.1", 0)
            answers = []
            for name in ("ok.test", "jeka.dev"):
                r, w = await real("127.0.0.1", front.sockets[0].getsockname()[1])
                w.write(hello(name))
                w.write_eof()
                answers.append(await asyncio.wait_for(r.read(), 10))
                w.close()
            return answers

        allowed, refused = asyncio.run(scenario())
        self.assertEqual(b"seen:" + b"\x16", allowed[:6])
        self.assertEqual(b"", refused)
        self.assertEqual({"ok.test"}, {h for _, h in gw["traffic"]})



class Outages(unittest.TestCase):
    @staticmethod
    def events(text):
        return [{"type": "user", "message": {"content": [{"type": "tool_result", "content": text}]}}]

    def test_throttled(self):
        for text in ("Received status code 429 from server: Too Many Requests", "HTTP/1.1 429 Too Many Requests", "central 429",
                     "curl: (22) The requested URL returned error: 429"):
            self.assertTrue(bench.throttled(self.events(text)), text)
        for text in ("429 tests passed", "NotesTest.kt:429: error: unresolved reference", "BUILD FAILED in 429s", "HTTP 404"):
            self.assertIsNone(bench.throttled(self.events(text)), text)


if __name__ == "__main__":
    unittest.main()
