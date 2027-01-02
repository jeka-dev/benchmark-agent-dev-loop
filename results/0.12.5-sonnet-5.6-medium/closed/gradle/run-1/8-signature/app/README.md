# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

The build downloads the Bootstrap Icons release (MIT licence) from GitHub, so it needs network access
on a clean checkout. The `book*.svg` icons are served at `/icons/<name>`, their list at `/icons/index.json`.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title","author"}` | 201 | 400, 422 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (`text/csv`) | 200 | |
| `POST /books/import` (`text/csv`) | 201 | 400, 422 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 |
| `GET /genres` | 200 | |

Title, author and borrower are limited to 255 characters.

A missing or blank value gets 422. An unreadable body (empty or malformed) or an overlong value gets 400.
A borrower can have at most 3 books on loan (names compared ignoring case).

CSV import expects UTF-8 and the header `title,author`. It is all-or-nothing: a blank line,
wrong column count or malformed quoting rejects the whole file. An exported file has
different columns, so it cannot be imported as is.

## Genres

Edit `catalog/genres.json` and rebuild. The build validates it against `catalog/genres.schema.json`
(codes must also be unique) and generates the `Genre` enum under `build/`.

## Signed library list

Building the jar also writes `libraries.json` and its detached signature `libraries.json.p7s` to
`build/libs/`. The key password is read from `SIGNING_PASSWORD` (default `library-demo`). Verify with:

```sh
openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s \
  -content build/libs/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```
