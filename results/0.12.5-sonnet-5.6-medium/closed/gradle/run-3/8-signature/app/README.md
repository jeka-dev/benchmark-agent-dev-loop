# Library API

Spring Boot REST API for books and loans, using JPA on in-memory H2. Requires Java 21.

    ./gradlew build                      # compile, test, package
    java -jar build/libs/library-1.0.0.jar   # listens on port 8080

Data is lost when the application stops.

| Method | Path                  | Success | Errors        |
|--------|-----------------------|---------|---------------|
| POST   | `/books`              | 201     | 400, 422      |
| GET    | `/books`              | 200     |               |
| GET    | `/books/{id}`         | 200     | 404           |
| POST   | `/books/{id}/loans`   | 201     | 400, 404, 409, 422 |
| POST   | `/loans/{id}/return`  | 200     | 404, 409      |

422 means a value is missing or blank; 400 means the request could not be read.
A borrower (name compared ignoring case) can have at most 3 books on loan; a further loan gets 409.

## CSV

- `GET /books/export` returns all books as UTF-8 `text/csv` (`id,title,author,available`).
- `POST /books/import` takes a UTF-8 `text/csv` body with the header `title,author`.
  Any invalid line rejects the whole file: 422 for a missing or blank value, 400 for malformed CSV. Empty lines are skipped.

      curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import

## Icons

The `fetchIcons` build task downloads Bootstrap Icons 1.11.3 (MIT licence), checks its SHA-256 and
embeds the `book*.svg` icons in the jar. They are served at `GET /icons/{name}`, and their names at
`GET /icons/index.json`. The first build, and any build after `clean`, needs access to github.com.

## Genres

`GET /genres` lists the genres. To add one, edit `catalog/genres.json` and rebuild. The
`generateGenres` build task validates that file against `catalog/genres.schema.json`, also requires
codes to be unique, and generates the `Genre` enum into `build/`.

## Signed library list

Every build of the jar also writes, next to it in `build/libs/`, `libraries.json` (the SHA-256 of each
embedded library) and `libraries.json.p7s` (a detached CMS signature in DER format). The key is
`signing/key.pem`; set `SIGNING_PASSWORD` to its password (default: `library-demo`). To verify:

    openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s \
        -content build/libs/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
