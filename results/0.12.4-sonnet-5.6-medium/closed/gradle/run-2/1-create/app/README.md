# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                      # compile, test, package
java -jar build/libs/library.jar     # serves http://localhost:8080
```

| Method and path            | Success | Errors   |
|----------------------------|---------|----------|
| `POST /books`              | 201     | 400      |
| `GET /books`               | 200     |          |
| `GET /books/{id}`          | 200     | 404      |
| `POST /books/{id}/loans`   | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  | 200     | 404, 409 |

`title`, `author` and `borrower` are limited to 255 characters (400 beyond that).
Data is lost when the application stops.
