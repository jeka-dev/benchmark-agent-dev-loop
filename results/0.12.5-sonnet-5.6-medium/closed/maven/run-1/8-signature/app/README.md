# Library API

Java 21, Spring Boot, JPA, in-memory H2.

    mvn package                  # build and run tests
    java -jar target/library.jar # serves on http://localhost:8080

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title","author"}` | 201 | 400, 422 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (`text/csv`) | 200 | |
| `POST /books/import` (`text/csv`, header `title,author`) | 201 | 400, 422 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 |

A missing or blank value (including an empty body) gets 422. Other bad input gets 400: unreadable JSON or CSV,
a wrong CSV header, too many CSV columns, or a title, author or borrower over 255 characters.

A borrower can have at most 3 books on loan (409 beyond that). Names are compared ignoring case.

CSV is UTF-8. An import is all or nothing; empty lines are skipped.
Errors are returned as `application/problem+json`. Data is lost on restart.

## Icons

`GET /icons/index.json` lists the embedded icons, and `GET /icons/{name}` returns one, e.g. `/icons/book.svg`.

The build downloads them from the Bootstrap Icons 1.11.3 release (`build-tools/FetchIcons.java`) and checks the
archive's SHA-256. This needs access to github.com on the first build and after every `mvn clean`.

## Genres

`GET /genres` lists the genres as `{"code", "label", "shelf", "minAge"}`.

They are defined in `catalog/genres.json`. The build checks it against `catalog/genres.schema.json`, then generates
the `Genre` enum from it (`build-tools/GenerateGenres.java`). To add a genre, edit the JSON file and rebuild.
A new *property* also needs a change in the generator.

## Delivery

Building the jar also writes, next to it in `target/`:

- `libraries.json`: the file name and SHA-256 of every library embedded in the jar;
- `libraries.json.p7s`: its detached CMS signature (DER, SHA-256 with RSA, certificate included).

The key is `signing/key.pem`. Its password is read from `SIGNING_PASSWORD` (default `library-demo`).
To check a delivery against the certificate you trust:

    openssl cms -verify -binary -inform DER -in libraries.json.p7s -content libraries.json \
        -CAfile certificate.pem -purpose any -out /dev/null
