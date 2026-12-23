# Library API

Spring Boot REST API to manage books and loans, backed by an in-memory H2 database (data is lost on shutdown).
Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Method and path           | Body                | Success | Errors        |
|---------------------------|---------------------|---------|---------------|
| `POST /books`             | `{"title","author"}`| 201     | 400, 422      |
| `GET /books`              |                     | 200     |               |
| `GET /books/{id}`         |                     | 200     | 404           |
| `GET /books/export`       |                     | 200     |               |
| `POST /books/import`      | CSV (see below)     | 201     | 400, 415, 422 |
| `POST /books/{id}/loans`  | `{"borrower"}`      | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                     | 200     | 404, 409      |
| `GET /icons/index.json`   |                     | 200     |               |
| `GET /icons/{file name}`  |                     | 200     | 404           |

A missing or blank value is rejected with 422, other invalid input (malformed body, text over 255 characters...) with 400.

A borrower can have at most 3 books on loan at the same time (names are compared ignoring case); a further loan gets 409.

The export is UTF-8 CSV with the columns `id,title,author,available`. The import takes a `text/csv` body (UTF-8 unless
the `Content-Type` declares another charset) whose first line is `title,author`; it creates all the books or, if any line
is invalid, none.

```sh
curl localhost:8080/books/export
curl -H "Content-Type: text/csv" --data-binary @books.csv localhost:8080/books/import
```

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com). They are not in the sources: the
`fetchIcons` task (`buildSrc`) downloads them during the build, checks the SHA-256 of the archive, and generates
`index.json`. The first build, and the first one after a `clean`, therefore needs access to github.com.
