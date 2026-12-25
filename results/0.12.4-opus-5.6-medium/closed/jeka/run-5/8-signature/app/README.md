# Library API

Spring Boot REST API to manage books and loans, on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build --clean     # run the tests and create the jar
java -jar jeka-output/work.jar    # start on http://localhost:8080 (Java 21)
```

`./jeka project: runJar` also starts it, without needing a Java installation.
The jar is named after the project directory.

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (CSV: `id,title,author,available`) | 200 | |
| `POST /books/import` (`text/csv` body: `title,author`) | 201 | 400 or 422 (nothing is imported), 415 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower at the limit, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |
| `GET /genres` | 200 | |
| `GET /icons/index.json` (names of the icons) | 200 | |
| `GET /icons/{name}`, as `/icons/book.svg` | 200 | 404 |

A missing or blank value gets 422, any other invalid content 400. A borrower can have at most 3 books on loan at the
same time; the case of the names is ignored.

Text fields are limited to 255 characters.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json` and
generates the `Genre` enum from it: to add a genre, add it to the file and build again.

The build downloads the icons from [Bootstrap Icons](https://github.com/twbs/icons), checks the archive and embeds the
`book*.svg` files in the jar: see `jeka-src/Custom.java`. The archive is kept in `.jeka-work`, so only the first build
needs the network for it.

Next to the jar, the build writes `libraries.json`, the SHA-256 of each library that the jar embeds, and
`libraries.json.p7s`, its detached CMS signature (DER), made with the key of `signing`. Set the password of the key in the
environment variable `SIGNING_PASSWORD` (default: `library-demo`). To check the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
