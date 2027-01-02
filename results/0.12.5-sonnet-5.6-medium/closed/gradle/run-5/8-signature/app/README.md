# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

    ./gradlew build                      # compile, test, package
    java -jar build/libs/library-1.0.0.jar

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| POST | /books | `{"title","author"}` | 201 | 400, 422 |
| GET | /books | | 200 | |
| GET | /books/{id} | | 200 | 404 |
| POST | /books/{id}/loans | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| POST | /loans/{id}/return | | 200 | 404, 409 |
| GET | /books/export | | 200 `text/csv` (`id,title,author,available`) | |
| POST | /books/import | `text/csv`, UTF-8, first line `title,author` | 201 `{"imported": n}` | 400, 422 |

Title, author and borrower are limited to 255 characters (400 if longer).

Import is all or nothing. Empty lines are skipped.

A missing or blank value gets 422; other invalid input (unreadable JSON or CSV, wrong CSV header, too long value)
gets 400. A borrower (name compared ignoring case) can have at most 3 books on loan; a further loan gets 409.

## Icons

The build downloads Bootstrap Icons 1.11.3 (so it needs access to github.com, at least after a `clean`), checks its
SHA-256 and embeds the `book*.svg` files. They are served at `/icons/<name>.svg`, and `/icons/index.json` lists them.

## Genres

Genres are defined in `catalog/genres.json`, checked against `catalog/genres.schema.json` by the build, which then
generates the `Genre` enum from it. To add a genre, edit the file and rebuild. `GET /genres` lists them.

## Signed library list

Building the jar also writes `build/libs/libraries.json` (the embedded libraries and their SHA-256) and
`libraries.json.p7s`, its detached CMS signature. The password of `signing/key.pem` is read from `SIGNING_PASSWORD`
(default `library-demo`). To verify, against a copy of the certificate that you already trust:

    openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s \
        -content build/libs/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
