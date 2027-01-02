# Library API

Java 21, Spring Boot, JPA, in-memory H2. Data is lost when the application stops.

    mvn package                          # build and test (needs access to github.com after a clean)
    java -jar target/library-1.0.0.jar   # listens on :8080

| Method | Path                 | Body                  | Success | Errors   |
|--------|----------------------|-----------------------|---------|----------|
| POST   | /books               | `{"title","author"}`  | 201     | 400, 422 |
| GET    | /books               |                       | 200     |          |
| GET    | /books/{id}          |                       | 200     | 404      |
| POST   | /books/{id}/loans    | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| POST   | /loans/{id}/return   |                       | 200     | 404, 409 |
| GET    | /books/export        |                       | 200     |          |
| POST   | /books/import        | `text/csv`            | 201     | 400, 415, 422 |

CSV is UTF-8. An import file starts with the line `title,author`; if any line is invalid
(including an empty line), nothing is imported.

    curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import

A missing or blank value gets 422. Other bad input gets 400, including title, author or borrower
longer than 255 characters.

A borrower can have at most 3 books on loan at a time (409 beyond that). Names are compared ignoring case.

## Icons

`GET /icons/{name}.svg` serves the Bootstrap Icons 1.11.3 (MIT licence) whose name starts with `book`,
and `GET /icons/index.json` lists them. They are not stored in the sources: the build downloads the
release archive, checks its SHA-256 and packages them (`build-tools/FetchIcons.java`).

## Genres

`GET /genres` lists the genres of `catalog/genres.json`. To add one, edit that file and rebuild: the build
validates it against `catalog/genres.schema.json`, also refuses two genres with the same code, and
generates the `Genre` enum (`build-tools/GenerateGenres.java`).

## Signed list of libraries

Each `mvn package` writes, next to the jar, `target/libraries.json` (name and SHA-256 of every embedded
library) and `target/libraries.json.p7s`, its detached CMS signature (`build-tools/SignLibraries.java`).
The key is `signing/key.pem`; its password is read from `SIGNING_PASSWORD` (default: the demo password).
To verify a delivery, against a copy of the certificate that you already trust:

    openssl cms -verify -binary -inform DER -purpose any -CAfile signing/certificate.pem \
        -in target/libraries.json.p7s -content target/libraries.json -out /dev/null
