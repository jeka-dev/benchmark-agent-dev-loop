#!/usr/bin/env python3
"""External acceptance test: checks the HTTP contract (scenario/contract.md) with plain HTTP calls.

Usage: acceptance.py http://127.0.0.1:8080     Exit code 0 when every check passes.
The agent never sees this file.
"""
import json
import sys
import urllib.error
import urllib.request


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


def subset(expected, actual):
    return isinstance(actual, dict) and all(
        k in actual and actual[k] == v and type(actual[k]) is type(v) for k, v in expected.items())


def run(base):
    checks = []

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
    expect("blank title refused", "POST", "/books", 400, {"title": "  ", "author": "X"})
    expect("missing author refused", "POST", "/books", 400, {"title": "X"})
    j = expect("list books", "GET", "/books", 200)
    check("list holds both books", isinstance(j, list) and
          sorted(x.get("id", -1) for x in j if isinstance(x, dict)) == sorted([b, b2]), j)
    expect("get a book", "GET", f"/books/{b}", 200, None, {"id": b, "title": "Dune", "available": True})
    expect("unknown book", "GET", "/books/999999", 404)
    expect("blank borrower refused", "POST", f"/books/{b}/loans", 400, {"borrower": ""})
    expect("missing borrower refused", "POST", f"/books/{b}/loans", 400, {})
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
    return checks


if __name__ == "__main__":
    result = run(sys.argv[1].rstrip("/"))
    for c in result:
        print(("PASS " if c["ok"] else "FAIL ") + c["name"] + (f"  ({c['detail']})" if c["detail"] else ""))
    sys.exit(0 if all(c["ok"] for c in result) else 1)
