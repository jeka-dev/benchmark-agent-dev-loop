# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
jeka project: build                             # run the tests and create the bootable jar
java -jar jeka-output/com.example.library.jar   # start on port 8080 (Java 21+)
```

| Request                    | Body                  | Success | Errors        |
|----------------------------|-----------------------|---------|---------------|
| `POST /books`              | `{"title", "author"}` | 201     | 400           |
| `GET /books`               |                       | 200     |               |
| `GET /books/{id}`          |                       | 200     | 404           |
| `POST /books/{id}/loans`   | `{"borrower"}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                       | 200     | 404, 409      |

Text fields must not be blank and are limited to 255 characters. Errors are returned as `application/problem+json`.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
