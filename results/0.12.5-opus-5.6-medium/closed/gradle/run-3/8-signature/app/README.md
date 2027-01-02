# Library API

Spring Boot REST API for books and loans, using JPA on in-memory H2. Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (CSV: `id,title,author,available`) | 200 | |
| `POST /books/import` (`text/csv`, first line `title,author`) | 201 | 400, 422; nothing imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower limit reached, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |
| `GET /genres` | 200 | |
| `GET /icons/index.json` (names of the icons) | 200 | |
| `GET /icons/{name}` e.g. `book.svg` | 200 | 404 |

A missing or blank value gets 422; other invalid input gets 400. A borrower can have at most 3 books
on loan at a time (names are compared ignoring case).

Text fields are limited to 1000 characters (400 beyond that). Data is lost on shutdown.

The icons come from [Bootstrap Icons](https://icons.getbootstrap.com). The `fetchIcons` task (in `buildSrc`)
downloads them during the build and checks the archive's SHA-256, so the first build, and any build after
`clean`, needs network access.

The genres are described in `catalog/genres.json`. The `generateGenres` task (in `buildSrc`) validates this file
against `catalog/genres.schema.json` and generates the `Genre` enum from it, so adding a genre there is enough.

Along with the jar, the `signLibraries` task (in `buildSrc`) writes `libraries.json`, the SHA-256 of each library
embedded in the jar, and `libraries.json.p7s`, its detached CMS signature. The password of `signing/key.pem` is
read from the environment variable `SIGNING_PASSWORD` (`library-demo` when not set). To check the signature:

```sh
openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s -content build/libs/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```
