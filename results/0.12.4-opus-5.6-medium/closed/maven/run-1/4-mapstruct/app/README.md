# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2).

```sh
mvn clean package                     # build and run the tests
java -jar target/library-1.0.0.jar    # listen on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201, `{"imported"}` | 400, 422 (nothing is imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |

A missing or blank value is a 422; other invalid input is a 400.
A borrower can have at most 3 books on loan at once (409 beyond that); names are compared ignoring case.

Text fields are limited to 255 characters (400 beyond that). Data is lost on shutdown.
