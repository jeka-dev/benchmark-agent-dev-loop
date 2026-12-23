# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on restart).
Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # serve on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 (already on loan) |
| `POST /loans/{id}/return` | | 200 | 404, 409 (already returned) |

Text fields are limited to 1000 characters (400 beyond that). Errors are returned as
`application/problem+json`.
