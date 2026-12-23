# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2).

```sh
mvn package                        # build and test
java -jar target/library-1.0.0.jar # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201, book | 400 |
| `GET /books` | | 200, array of books | |
| `GET /books/{id}` | | 200, book | 404 |
| `GET /books/export` | | 200, CSV `id,title,author,available` | |
| `POST /books/import` | CSV `title,author` | 201, `{"imported"}` | 400, nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201, loan | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | | 200, loan | 404, 409 already returned |

Text fields are limited to 255 characters. Errors are returned as `application/problem+json`.
CSV is UTF-8 (`text/csv`); empty lines are ignored on import.
Data is lost when the application stops.
