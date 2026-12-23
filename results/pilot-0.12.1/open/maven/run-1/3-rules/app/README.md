# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2).

```sh
mvn package                        # build and test
java -jar target/library-1.0.0.jar # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201, book | 422 |
| `GET /books` | | 200, array of books | |
| `GET /books/{id}` | | 200, book | 404 |
| `GET /books/export` | | 200, CSV `id,title,author,available` | |
| `POST /books/import` | CSV `title,author` | 201, `{"imported"}` | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201, loan | 404, 422, 409 already on loan or borrower limit reached |
| `POST /loans/{id}/return` | | 200, loan | 404, 409 already returned |

A missing or blank value gives 422. Malformed content, or a text over 255 characters, gives 400.
A borrower can have at most 3 books on loan at a time (names are compared ignoring case).
Errors are returned as `application/problem+json`.
CSV is UTF-8 (`text/csv`); empty lines are ignored on import.
Data is lost when the application stops.
