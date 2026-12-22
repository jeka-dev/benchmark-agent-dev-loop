# Library API

Spring Boot REST API to manage books and loans, backed by an in-memory H2 database (data is lost on shutdown).
Requires Java 21 and Maven.

```sh
mvn clean package                    # build and run the tests
java -jar target/library-1.0.0.jar   # listens on http://localhost:8080
```

| Method and path          | Body                | Success | Errors        |
|--------------------------|---------------------|---------|---------------|
| `POST /books`            | `title`, `author`   | 201     | 400           |
| `GET /books`             |                     | 200     |               |
| `GET /books/{id}`        |                     | 200     | 404           |
| `GET /books/export`      |                     | 200     |               |
| `POST /books/import`     | CSV (`text/csv`)    | 201     | 400, 415      |
| `POST /books/{id}/loans` | `borrower`          | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`|                     | 200     | 404, 409      |

The CSV export has the columns `id,title,author,available`. The import expects the header `title,author`; it is all or
nothing, and the error names the first invalid record. Both use UTF-8, and the import skips empty lines.

```sh
curl http://localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv http://localhost:8080/books/import
```

Text fields are limited to 255 characters (400 beyond that). Errors use the RFC 9457 `application/problem+json` format.
