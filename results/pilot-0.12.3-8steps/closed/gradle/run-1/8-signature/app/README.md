# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on restart).
Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # serve on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv` | 201 | 400, 422 (nothing is imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 (already on loan, or borrower at the limit), 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 (already returned) |
| `GET /genres` | | 200 | |
| `GET /icons/{name}.svg` | | 200, `image/svg+xml` | 404 |
| `GET /icons/index.json` | | 200, names of the icons | |

The export starts with the line `id,title,author,available`; an import must start with `title,author`.
Both use standard CSV quoting (RFC 4180). An import is read as UTF-8 unless its `Content-Type` declares
another charset, and its empty lines are ignored.

```sh
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

A borrower can have at most 3 books on loan at the same time; names are compared ignoring case.

A missing or blank value is refused with 422. Other invalid input (malformed JSON or CSV, text over
1000 characters) is refused with 400. Errors are returned as `application/problem+json`.

The icons are the `book*.svg` files of [Bootstrap Icons](https://github.com/twbs/icons) 1.11.3. The `fetchIcons`
Gradle task downloads them as part of the build, checks the archive's SHA-256 and generates `index.json`, all under
`build/generated/icons`. The first build, and the first one after a `clean`, therefore need access to github.com.

The genres are described in `catalog/genres.json`. As part of the build, the `generateGenres` Gradle task (in
`gradle/genres.gradle`) validates this file against `catalog/genres.schema.json`, also refuses two genres with the
same code, and generates the `Genre` enum under `build/generated/sources/genres`. To add a genre, add it to
`genres.json` and build.

Each build of the jar also writes, next to it, `libraries.json` (the name and SHA-256 of every library embedded in
the jar) and `libraries.json.p7s`, its detached CMS signature. This is done by the `signLibraries` Gradle task (in
`gradle/signing.gradle`) with `signing/key.pem`, whose password is read from the environment variable
`SIGNING_PASSWORD` (`library-demo` by default). To verify the signature:

```sh
openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s -content build/libs/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```
