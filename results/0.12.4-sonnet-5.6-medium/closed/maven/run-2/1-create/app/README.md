# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

```sh
mvn package                     # build and run the tests
java -jar target/library.jar    # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |

`title`, `author` and `borrower` must be non-blank and at most 255 characters.
