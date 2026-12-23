# Library API

Spring Boot REST API to manage books and loans, stored in an in-memory H2 database (data is lost on shutdown).

Requires Java 21 and Maven.

```sh
mvn clean package                    # build and test
java -jar target/library-1.0.0.jar   # run on http://localhost:8080
```

| Request                    | Body              | Success | Errors        |
|----------------------------|-------------------|---------|---------------|
| `POST /books`              | `title`, `author` | 201     | 400           |
| `GET /books`               |                   | 200     |               |
| `GET /books/{id}`          |                   | 200     | 404           |
| `GET /books/export`        |                   | 200     |               |
| `POST /books/import`       | CSV, see below    | 201     | 400, 415      |
| `POST /books/{id}/loans`   | `borrower`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                   | 200     | 404, 409      |

`GET /books/export` returns `text/csv` in UTF-8, with the columns `id,title,author,available`.

`POST /books/import` takes a `text/csv` body whose first line is `title,author`. It is read as UTF-8 unless the
`Content-Type` gives another charset. If any line is invalid, nothing is imported.

```sh
curl -H 'Content-Type: text/csv' --data-binary @books.csv http://localhost:8080/books/import
```

Text fields are limited to 255 characters. Errors are returned as `application/problem+json`.
