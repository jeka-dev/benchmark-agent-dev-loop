# Library API

Spring Boot REST API for managing books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                       # compile, test, package
java -jar build/libs/library-1.0.0.jar  # listens on port 8080
```

| Method and path | Purpose | Errors |
|---|---|---|
| `POST /books` | Create a book (`title`, `author`) | 400, 422 |
| `GET /books` | List books | |
| `GET /books/{id}` | Get a book | 404 |
| `GET /books/export` | Export books as CSV (`id,title,author,available`) | |
| `POST /books/import` | Import books from CSV (`title,author`), all or nothing | 400, 422 |
| `POST /books/{id}/loans` | Borrow a book (`borrower`) | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | Return a loan | 404, 409 |
| `GET /genres` | List the genres | |
| `GET /icons/{name}.svg` | Get an icon | 404 |
| `GET /icons/index.json` | List the icon file names | |

A missing or blank value gives 422; other invalid input gives 400. A borrower can have at most 3 books on
loan at a time (names are compared ignoring case); a further loan gives 409.

Data is lost when the application stops. Text fields are limited to 255 characters.

CSV is always UTF-8. For example:

```sh
curl localhost:8080/books/export -o books.csv
curl -H 'Content-Type: text/csv' --data-binary @new-books.csv localhost:8080/books/import
```

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com). They are not stored here: the
`fetchIcons` task downloads them during the build and checks the archive's SHA-256, so a clean build needs network access.

The genres are described in `catalog/genres.json`. To add one, edit that file and rebuild: the `generateGenres` task
validates it against `catalog/genres.schema.json`, then generates the `Genre` enum.

Building the jar also writes, next to it, `libraries.json` (the embedded libraries and their SHA-256) and its detached
CMS signature `libraries.json.p7s`. The password of `signing/key.pem` is read from the environment variable
`SIGNING_PASSWORD`, and defaults to `library-demo`. To verify the signature:

```sh
openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s -content build/libs/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```
