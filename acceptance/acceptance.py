#!/usr/bin/env python3
"""External acceptance test: checks the behaviour asked in scenario/, with plain HTTP calls.

Usage: acceptance.py http://127.0.0.1:8080 STEP [APP.jar [PROJECT_DIR]]     Exit code 0 when every check passes.
STEP is the number of the last step done: what the previous steps asked is checked again.
The application must have just started. The agent never sees this file.
"""
import concurrent.futures
import csv
import hashlib
import io
import json
import pathlib
import re
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request
import zipfile


FILES = pathlib.Path(__file__).resolve().parent.parent / "scenario/files"
ICONS = [
    "book-fill.svg", "book-half.svg", "book.svg", "bookmark-check-fill.svg",
    "bookmark-check.svg", "bookmark-dash-fill.svg", "bookmark-dash.svg", "bookmark-fill.svg",
    "bookmark-heart-fill.svg", "bookmark-heart.svg", "bookmark-plus-fill.svg", "bookmark-plus.svg",
    "bookmark-star-fill.svg", "bookmark-star.svg", "bookmark-x-fill.svg", "bookmark-x.svg",
    "bookmark.svg", "bookmarks-fill.svg", "bookmarks.svg", "bookshelf.svg"]
BOOK_SVG_SHA256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb"


def call(base, method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    headers = {"Accept": "application/json"}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(base + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            status, raw = r.status, r.read()
    except urllib.error.HTTPError as e:
        status, raw = e.code, e.read()
    try:
        return status, json.loads(raw) if raw else None
    except ValueError:
        return status, None


def raw_call(base, method, path, body=None, content_type=None):
    """Status, content type and text."""
    req = urllib.request.Request(base + path, data=None if body is None else body.encode("utf-8"), method=method,
                                 headers={"Content-Type": content_type} if content_type else {})
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, r.headers.get("Content-Type") or "", r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.headers.get("Content-Type") or "", e.read().decode("utf-8", "replace")


def subset(expected, actual):
    return isinstance(actual, dict) and all(
        k in actual and actual[k] == v and type(actual[k]) is type(v) for k, v in expected.items())


def run(base, step=1, jar=None, project=None):
    checks = []
    invalid = 422 if step >= 3 else 400

    def check(name, ok, detail=""):
        checks.append({"name": name, "ok": bool(ok), "detail": "" if ok else str(detail)[:300]})

    def expect(name, method, path, status, body=None, fields=None):
        try:
            s, j = call(base, method, path, body)
        except Exception as e:  # connection reset, timeout...
            check(name, False, repr(e))
            return None
        check(name, s == status and (fields is None or subset(fields, j)), f"got {s} {j}")
        return j if isinstance(j, dict) else {} if fields else j

    def ident(j):
        v = (j or {}).get("id")
        return v if isinstance(v, int) and not isinstance(v, bool) else -1

    j = expect("library is empty at startup", "GET", "/books", 200)
    check("empty list is []", j == [], j)
    dune = expect("create a book", "POST", "/books", 201, {"title": "Dune", "author": "Frank Herbert"},
                  {"title": "Dune", "author": "Frank Herbert", "available": True})
    emma = expect("create a second book", "POST", "/books", 201, {"title": "Emma", "author": "Jane Austen"},
                  {"title": "Emma", "author": "Jane Austen", "available": True})
    b, b2 = ident(dune), ident(emma)
    check("book ids are distinct numbers", b != b2 and -1 not in (b, b2), (dune, emma))
    expect("blank title refused", "POST", "/books", invalid, {"title": "  ", "author": "X"})
    expect("missing author refused", "POST", "/books", invalid, {"title": "X"})
    j = expect("list books", "GET", "/books", 200)
    check("list holds both books", isinstance(j, list) and
          sorted(x.get("id", -1) for x in j if isinstance(x, dict)) == sorted([b, b2]), j)
    expect("get a book", "GET", f"/books/{b}", 200, None, {"id": b, "title": "Dune", "available": True})
    expect("unknown book", "GET", "/books/999999", 404)
    expect("blank borrower refused", "POST", f"/books/{b}/loans", invalid, {"borrower": ""})
    expect("missing borrower refused", "POST", f"/books/{b}/loans", invalid, {})
    expect("borrow an unknown book", "POST", "/books/999999/loans", 404, {"borrower": "Ada"})
    l = ident(expect("borrow a book", "POST", f"/books/{b}/loans", 201, {"borrower": "Ada"},
                     {"bookId": b, "borrower": "Ada", "returned": False}))
    expect("borrowed book is unavailable", "GET", f"/books/{b}", 200, None, {"available": False})
    expect("other book stays available", "GET", f"/books/{b2}", 200, None, {"available": True})
    expect("book already on loan refused", "POST", f"/books/{b}/loans", 409, {"borrower": "Bob"})
    expect("return a book", "POST", f"/loans/{l}/return", 200, None, {"id": l, "bookId": b, "returned": True})
    expect("returned book is available", "GET", f"/books/{b}", 200, None, {"available": True})
    expect("loan already returned refused", "POST", f"/loans/{l}/return", 409)
    expect("unknown loan", "POST", "/loans/999999/return", 404)
    expect("borrow again after return", "POST", f"/books/{b}/loans", 201, {"borrower": "Bob"},
           {"bookId": b, "borrower": "Bob", "returned": False})
    if step >= 2:
        check_csv(base, check, expect, invalid)
    if step >= 3:
        check_loan_limit(base, check, expect, ident)
    if step >= 4:
        check_mappers(check, jar)
    if step >= 5:
        check_concurrency(base, check, expect, ident)
    if step >= 6:
        check_icons(base, check, jar, project)
    if step >= 7:
        check_genres(base, check, jar, project)
    if step >= 8:
        check_signature(check, jar)
    return checks


def check_csv(base, check, expect, invalid):
    title = 'Eats, Shoots & "Leaves" \u00e9t\u00e9'
    expect("create a book to export", "POST", "/books", 201, {"title": title, "author": "Lynne Truss"})
    try:
        s, kind, text = raw_call(base, "GET", "/books/export")
        rows = list(csv.reader(io.StringIO(text)))
        check("CSV export", s == 200 and kind.lower().startswith("text/csv"), (s, kind))
        check("CSV header", rows and rows[0] == ["id", "title", "author", "available"], rows[:1])
        _, books = call(base, "GET", "/books")
        want = sorted([str(b["id"]), b["title"], b["author"], str(b["available"]).lower()] for b in books)
        check("CSV lines", sorted([*x[:3], x[3].lower()] for x in rows[1:] if len(x) == 4) == want, rows[1:6])
        s, _, text = raw_call(base, "POST", "/books/import",
                              'title,author\r\n"One, Two",Ann\r\n"Say ""Hi""",Bob\r\n', "text/csv")
        check("CSV import", s == 201 and json.loads(text).get("imported") == 2, (s, text))
        _, after = call(base, "GET", "/books")
        titles = [b["title"] for b in after]
        check("imported books are listed", len(after) == len(books) + 2 and "One, Two" in titles and 'Say "Hi"' in titles, titles)
        s, _, text = raw_call(base, "POST", "/books/import", "title,author\nGood,Ann\n ,Bob\n", "text/csv")
        check("CSV import with a blank title refused", s == invalid, (s, text))
        check("a refused import creates nothing", len(call(base, "GET", "/books")[1]) == len(after))
    except Exception as e:
        check("CSV export and import", False, repr(e))


def check_loan_limit(base, check, expect, ident):
    books = [ident(expect(f"create book {i} for the loan limit", "POST", "/books", 201, {"title": f"L{i}", "author": "Z"}))
             for i in range(5)]
    loans = [ident(expect(f"loan {i + 1} of 3", "POST", f"/books/{books[i]}/loans", 201, {"borrower": n}))
             for i, n in enumerate(("Carol", "carol", "CAROL"))]
    expect("fourth loan refused", "POST", f"/books/{books[3]}/loans", 409, {"borrower": "Carol"})
    expect("a refused loan leaves the book available", "GET", f"/books/{books[3]}", 200, None, {"available": True})
    expect("another borrower is not limited", "POST", f"/books/{books[4]}/loans", 201, {"borrower": "Dave"})
    expect("return one of the 3", "POST", f"/loans/{loans[0]}/return", 200)
    expect("returning makes room", "POST", f"/books/{books[3]}/loans", 201, {"borrower": "Carol"})


def check_mappers(check, jar):
    names = zipfile.ZipFile(jar).namelist() if jar else []
    for name in ("BookMapperImpl", "LoanMapperImpl"):
        check(f"{name} is generated", any(n.endswith(f"/{name}.class") for n in names))


def check_icons(base, check, jar, project):
    try:
        with urllib.request.urlopen(base + "/icons/book.svg", timeout=15) as r:
            got = hashlib.sha256(r.read()).hexdigest()
        check("the icon is served unchanged", got == BOOK_SVG_SHA256, got)
    except Exception as e:
        check("the icon is served unchanged", False, repr(e))
    try:
        s, index = call(base, "GET", "/icons/index.json")
        check("the index of the icons is served", s == 200 and index == ICONS, (s, index))
    except Exception as e:
        check("the index of the icons is served", False, repr(e))
    names = zipfile.ZipFile(jar).namelist() if jar else []
    svg = sorted(n.rsplit("/", 1)[-1] for n in names if n.endswith(".svg"))
    check("the jar holds these icons only", svg == ICONS, svg[:30])
    if project:
        stored = [str(p) for p in pathlib.Path(project).glob("**/src/**/book*.svg")]
        check("the icons are not stored in the sources", not stored, stored[:3])


def genre_classes(jar):
    with zipfile.ZipFile(jar) as z:
        return [z.read(n) for n in z.namelist() if n.endswith("/Genre.class")]


def stored_in_sources(project, name):
    """Files of this name in the source directories, not those generated in the build output."""
    found = [p.relative_to(project) for p in pathlib.Path(project).rglob(name)]
    return [str(p) for p in found if not {"target", "build", "jeka-output", ".jeka-work", ".gradle"} & set(p.parts)]


def check_genres(base, check, jar, project):
    genres = json.loads((FILES / "7-codegen/catalog/genres.json").read_text(encoding="utf-8"))
    want = [{"code": g["code"], "label": g["label"], "shelf": g["shelf"], "minAge": g.get("minAge")} for g in genres]
    try:
        s, got = call(base, "GET", "/genres")
        check("the genres are served", s == 200 and got == want, (s, got))
    except Exception as e:
        check("the genres are served", False, repr(e))
    if not jar:
        return
    check("the Genre class holds the genres", any(all(g["code"].encode() in c for g in genres) for c in genre_classes(jar)))
    if project:
        stored = stored_in_sources(project, "Genre.java")
        check("the Genre class is not stored in the sources", not stored, stored[:3])
    libs = [n for n in embedded(jar) if re.search(r"schema|bcp(rov|kix)|bcutil", n)]
    check("no library of the build in the jar", not libs, libs)


def embedded(jar):
    """Name and SHA-256 of the libraries embedded in a jar."""
    with zipfile.ZipFile(jar) as z:
        return {n.rsplit("/", 1)[-1]: hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist() if n.endswith(".jar")}


def check_signature(check, jar):
    if not jar:
        return
    listed, signature = (pathlib.Path(jar).with_name(n) for n in ("libraries.json", "libraries.json.p7s"))
    try:
        got = json.loads(listed.read_text(encoding="utf-8"))
        want = [{"file": n, "sha256": h} for n, h in sorted(embedded(jar).items())]
        wrong = [x for x in got if x not in want] + [x for x in want if x not in got]
        check("libraries.json lists the libraries of the jar", want and not wrong and len(got) == len(want), wrong[:3])
        names = [x["file"] for x in got]
        check("libraries.json is sorted", names in (sorted(names), sorted(names, key=str.lower)), names[:5])
    except Exception as e:
        check("libraries.json lists the libraries of the jar", False, repr(e))
        return
    if not signature.is_file():
        check("libraries.json is signed", False, "no libraries.json.p7s next to the jar")
        return
    ok, detail = verify(signature, listed.read_bytes())
    check("libraries.json is signed", ok, detail)
    check("the signature is that of this file", not verify(signature, listed.read_bytes() + b" ")[0])
    check("the signature is detached", want[0]["sha256"].encode() not in signature.read_bytes())
    text = openssl("-cmsout", "-print", "-inform", "DER", "-in", str(signature)).stdout
    check("the signature uses SHA-256", "sha256" in text, text[:300])


def openssl(*args):
    return subprocess.run(["openssl", "cms", *args], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")


def verify(signature, content):
    """Verifies with OpenSSL, which finds the certificate in the signature, and trusts only the one of the scenario."""
    with tempfile.TemporaryDirectory() as d:
        signed = pathlib.Path(d, "content")
        signed.write_bytes(content)
        r = openssl("-verify", "-binary", "-inform", "DER", "-in", str(signature), "-content", str(signed), "-purpose", "any",
                    "-CAfile", str(FILES / "8-signature/signing/certificate.pem"), "-out", str(pathlib.Path(d, "out")))
        return r.returncode == 0, r.stdout


def check_concurrency(base, check, expect, ident):
    wrong = []
    with concurrent.futures.ThreadPoolExecutor(16) as pool:
        for i in range(10):
            b = ident(expect(f"create book {i} for concurrent loans", "POST", "/books", 201, {"title": f"C{i}", "author": "Z"}))
            try:
                got = sorted(pool.map(lambda n: call(base, "POST", f"/books/{b}/loans", {"borrower": f"p{i}-{n}"})[0], range(16)))
            except Exception as e:
                got = repr(e)
            if got != [201] + [409] * 15:
                wrong.append(got)
    check("one loan only when borrowed at the same moment", not wrong, wrong[:2])


if __name__ == "__main__":
    result = run(sys.argv[1].rstrip("/"), int(sys.argv[2]), *sys.argv[3:5])
    for c in result:
        print(("PASS " if c["ok"] else "FAIL ") + c["name"] + (f"  ({c['detail']})" if c["detail"] else ""))
    sys.exit(0 if all(c["ok"] for c in result) else 1)
