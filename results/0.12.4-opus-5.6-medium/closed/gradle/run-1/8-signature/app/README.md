# Library API

Spring Boot REST API managing books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Method and path          | Body                | Success | Errors        |
|--------------------------|---------------------|---------|---------------|
| `POST /books`            | `title`, `author`   | 201     | 400, 422      |
| `GET /books`             |                     | 200     |               |
| `GET /books/{id}`        |                     | 200     | 404           |
| `GET /books/export`      |                     | 200     |               |
| `POST /books/import`     | CSV: `title,author` | 201     | 400, 415, 422 |
| `POST /books/{id}/loans` | `borrower`          | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`|                     | 200     | 404, 409      |
| `GET /genres`            |                     | 200     |               |

A missing or blank value is refused with 422; any other invalid request with 400.
A borrower can have at most 3 books on loan at a time (names are compared ignoring case); a further loan is refused with 409.

CSV is exchanged as `text/csv` in UTF-8. The import is all or nothing:

```sh
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

The book icons of [Bootstrap Icons](https://icons.getbootstrap.com) are served under `/icons`, for example
`/icons/book.svg`; `/icons/index.json` lists them. The `fetchIcons` task (in `buildSrc`) downloads them during the
build, so the first build and any build after a `clean` need access to GitHub.

The genres come from `catalog/genres.json`. During the build, the `generateGenres` task (in `buildSrc`) validates this
file against `catalog/genres.schema.json` and generates the `Genre` enum from it: to add a genre, only edit this file.

Building the jar also writes, next to it, `libraries.json` (the embedded libraries and their SHA-256) and its detached
CMS signature `libraries.json.p7s`, made with `signing/key.pem`. The `SIGNING_PASSWORD` environment variable gives the
password of this key (`library-demo` by default). To check the signature:

```sh
openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s -content build/libs/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Text fields are limited to 255 characters. Data is lost when the application stops.
