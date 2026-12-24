# Library API

Spring Boot REST API to manage books and loans, with JPA on an in-memory H2 database (data is lost on restart).
Requires Java 21, which JeKa downloads if needed.

```shell
./jeka project: build                    # run the tests and create the jar
java -jar jeka-output/org.acme.library.jar   # listens on port 8080
```

| Request                   | Body                  | Success | Errors        |
|---------------------------|-----------------------|---------|---------------|
| `POST /books`             | `{"title", "author"}` | 201     | 400, 422      |
| `GET /books`              |                       | 200     |               |
| `GET /books/export`       |                       | 200     |               |
| `POST /books/import`      | CSV (`text/csv`)      | 201     | 400, 422      |
| `GET /books/{id}`         |                       | 200     | 404           |
| `POST /books/{id}/loans`  | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409      |

A missing or blank value gets 422. Other invalid requests get 400, as values over 255 characters (titles, authors,
borrower names). A borrower (name compared ignoring case) can have at most 3 books on loan: a further loan gets 409.

CSV export has the columns `id,title,author,available`. Import expects `title,author` as first line, is UTF-8 unless
the `Content-Type` sets another charset, skips empty lines, and imports nothing if any line is invalid.

`GET /icons/index.json` lists the embedded icons, each served at `GET /icons/{name}`. The build downloads them (see
[jeka-src/Custom.java](jeka-src/Custom.java)), so the first one needs access to github.com.

`GET /genres` lists the genres of [catalog/genres.json](catalog/genres.json). The build validates this file against
its schema and generates the `Genre` enum from it: rebuild after changing it.

Each jar comes with `jeka-output/libraries.json`, the SHA-256 of the libraries it embeds, and its signature
`libraries.json.p7s`. The key in `signing/` is decrypted with `SIGNING_PASSWORD` (`library-demo` by default). To verify:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Build commands and project conventions are in [AGENTS.md](AGENTS.md).
