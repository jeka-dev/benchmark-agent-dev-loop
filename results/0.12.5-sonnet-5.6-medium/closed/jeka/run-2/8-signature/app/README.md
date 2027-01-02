# Library API

Spring Boot REST API managing books and loans, with JPA on an in-memory H2 database (data is lost on restart).
Java 21, built with [JeKa](https://jeka.dev).

```shell
jeka project: test pack                    # run the tests, create the jar
java -jar jeka-output/com.example.library.jar   # listens on port 8080
```

Without a local Java installation, `jeka -p` runs the built jar with the JDK that JeKa downloaded.

| Method and path            | Body              | Success | Errors   |
|----------------------------|-------------------|---------|----------|
| `POST /books`              | `title`, `author` | 201     | 400, 422 |
| `GET /books`               |                   | 200     |          |
| `GET /books/export`        |                   | 200     |          |
| `POST /books/import`       | CSV `title,author` | 201    | 400, 422 |
| `GET /books/{id}`          |                   | 200     | 404      |
| `POST /books/{id}/loans`   | `borrower`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                   | 200     | 404, 409 |

`title`, `author` and `borrower` must be non-blank (422 otherwise) and at most 255 characters (400 otherwise).

A borrower, compared ignoring case, can have at most 3 books on loan at a time (409 beyond).

CSV files are UTF-8 (`text/csv`). An import is all or nothing, and blank lines are skipped.

The build downloads Bootstrap Icons (checksum verified, cached in `.jeka-work`) and embeds the `book*.svg` ones, so
the first build needs network access. The application serves them at `/icons/<name>`, listed by `/icons/index.json`.
See [jeka-src/Custom.java](jeka-src/Custom.java).

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`
and generates the `Genre` enum from it, see [jeka-src/GenreGenerator.java](jeka-src/GenreGenerator.java).

Each time the jar is built, `libraries.json` (the libraries it embeds, with their SHA-256) and its detached CMS
signature `libraries.json.p7s` are written next to it. The password of `signing/key.pem` is read from
`SIGNING_PASSWORD` (default: `library-demo`). To verify a delivery, with a copy of the certificate you already trust:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Build conventions are in [AGENTS.md](AGENTS.md).
