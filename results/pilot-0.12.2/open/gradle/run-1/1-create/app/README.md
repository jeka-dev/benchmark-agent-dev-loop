# Library API

Spring Boot REST API to manage books and loans, backed by an in-memory H2 database (data is lost on shutdown).
Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Method and path           | Body                | Success | Errors        |
|---------------------------|---------------------|---------|---------------|
| `POST /books`             | `{"title","author"}`| 201     | 400           |
| `GET /books`              |                     | 200     |               |
| `GET /books/{id}`         |                     | 200     | 404           |
| `POST /books/{id}/loans`  | `{"borrower"}`      | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                     | 200     | 404, 409      |

Text fields are limited to 255 characters; longer values are rejected with 400.
