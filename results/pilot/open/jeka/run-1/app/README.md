# Library API

REST API managing books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev).

## Build and run

`./jeka` installs JeKa and the JDK if needed; an installed `jeka` works as well.

```shell
./jeka project: build                 # clean, compile, test, create the jar
java -jar jeka-output/com.example.library.jar # needs Java 21+, listens on port 8080
```

## Endpoints

| Request                   | Body                               | Success | Errors                                             |
|---------------------------|------------------------------------|---------|----------------------------------------------------|
| `POST /books`             | `{"title": "...", "author": "..."}` | 201     | 400 invalid title or author                        |
| `GET /books`              |                                    | 200     |                                                    |
| `GET /books/{id}`         |                                    | 200     | 404 unknown book                                   |
| `POST /books/{id}/loans`  | `{"borrower": "..."}`              | 201     | 400 invalid borrower, 404 unknown book, 409 on loan |
| `POST /loans/{id}/return` |                                    | 200     | 404 unknown loan, 409 already returned             |

Text fields must not be blank and are limited to 255 characters. Error bodies are `application/problem+json`.

More build commands and project conventions are in [AGENTS.md](AGENTS.md).
