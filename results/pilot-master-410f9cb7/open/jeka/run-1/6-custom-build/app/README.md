# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
jeka project: build                             # run the tests and create the bootable jar
java -jar jeka-output/com.example.library.jar   # start on port 8080 (Java 21+)
```

| Request                    | Body                  | Success | Errors             |
|----------------------------|-----------------------|---------|--------------------|
| `POST /books`              | `{"title", "author"}` | 201     | 400, 422           |
| `GET /books`               |                       | 200     |                    |
| `GET /books/{id}`          |                       | 200     | 404                |
| `GET /books/export`        |                       | 200     |                    |
| `POST /books/import`       | CSV: `title,author`   | 201     | 400, 415, 422      |
| `POST /books/{id}/loans`   | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                       | 200     | 404, 409           |
| `GET /icons/index.json`     |                       | 200     |                    |
| `GET /icons/{name}`        |                       | 200     | 404                |

A missing or blank value is refused with 422, and any other invalid request, such as a text over 255 characters, with 400.
A borrower can have 3 books on loan at most, comparing names ignoring case: a further loan is refused with 409.
Errors are returned as `application/problem+json`.

Books are exported and imported as `text/csv`, in UTF-8. The first line is `id,title,author,available` for an export,
and must be `title,author` for an import. An import creates all the books, or none if any line is invalid.

```shell
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com), and `index.json` is the array of
their names. The build downloads them, checks their SHA-256 and embeds them in the jar: see
[jeka-src/Icons.java](jeka-src/Icons.java). The first build needs access to github.com.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
