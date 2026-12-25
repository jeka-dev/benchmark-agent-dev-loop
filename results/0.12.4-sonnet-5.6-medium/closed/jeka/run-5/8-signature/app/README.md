# Library API

Spring Boot REST API managing books and loans, with JPA on an in-memory H2 database (data is lost on restart). Java 21, built with [JeKa](https://jeka.dev).

```shell
jeka project: build --clean         # run the tests and create jeka-output/work.jar
java -jar jeka-output/work.jar      # listens on port 8080
```

`./jeka` can replace `jeka` if JeKa is not installed. The jar is named after the project directory.

The build (`jeka-src/Custom.java`) downloads Bootstrap Icons 1.11.3, checks its SHA-256, and embeds the `book*.svg` icons. The first build needs access to GitHub; the archive is then cached in `.jeka-work`.

It also validates `catalog/genres.json` against `catalog/genres.schema.json` (codes must be unique too) and generates the `Genre` enum from it: to add a genre, edit that file and build.

Once the jar is created, the build writes `jeka-output/libraries.json` (embedded libraries and their SHA-256) and its detached CMS signature `libraries.json.p7s`. The key in `signing/` is decrypted with `SIGNING_PASSWORD` (default `library-demo`). To verify:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title","author"}` | 201, book | 400, 422 |
| `GET /books` | | 200, books | |
| `GET /books/{id}` | | 200, book | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201, loan | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200, loan | 404, 409 |
| `GET /books/export` | | 200, `text/csv` (UTF-8): `id,title,author,available` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201, `{"imported"}` | 400, 422 (nothing imported) |
| `GET /genres` | | 200, `{"code","label","shelf","minAge"}` in file order | |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}` | | 200, `image/svg+xml` | 404 |

A missing or blank value gets 422; other invalid input (malformed JSON or CSV, value over 255 characters) gets 400.

A borrower (name compared ignoring case) can have at most 3 books on loan: a further loan gets 409.
