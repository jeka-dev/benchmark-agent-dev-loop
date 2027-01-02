# Library API

Java 21, Spring Boot, JPA, in-memory H2.

    mvn package                  # build and run tests
    java -jar target/library.jar # serves on http://localhost:8080

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title","author"}` | 201 | 400 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (`text/csv`) | 200 | |
| `POST /books/import` (`text/csv`, header `title,author`) | 201 | 400 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 |
| `POST /loans/{id}/return` | 200 | 404, 409 |

Title, author and borrower are limited to 255 characters (400 beyond that).
CSV is UTF-8. An import is all or nothing; empty lines are skipped.
Errors are returned as `application/problem+json`. Data is lost on restart.
