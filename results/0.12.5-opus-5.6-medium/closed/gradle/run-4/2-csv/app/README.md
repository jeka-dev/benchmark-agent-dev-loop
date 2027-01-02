# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2).

    ./gradlew build                        # compile, test, package
    java -jar build/libs/library-1.0.0.jar # listens on port 8080

| Method and path | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201 | 400 (nothing imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |

Text fields are limited to 255 characters (400 beyond that). Data is lost when the application stops.
