# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                       # compile, test, package
java -jar build/libs/library-1.0.0.jar  # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 (already on loan) |
| `POST /loans/{id}/return` | | 200 | 404, 409 (already returned) |

Text fields are limited to 255 characters (400 beyond that). Data is lost when the application stops.
