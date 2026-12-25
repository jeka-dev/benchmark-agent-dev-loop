# Library API

Spring Boot REST API for managing books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                       # compile, test, package
java -jar build/libs/library-1.0.0.jar  # listens on port 8080
```

| Method and path | Purpose | Errors |
|---|---|---|
| `POST /books` | Create a book (`title`, `author`) | 400 |
| `GET /books` | List books | |
| `GET /books/{id}` | Get a book | 404 |
| `POST /books/{id}/loans` | Borrow a book (`borrower`) | 400, 404, 409 |
| `POST /loans/{id}/return` | Return a loan | 404, 409 |

Data is lost when the application stops. Text fields are limited to 255 characters.
