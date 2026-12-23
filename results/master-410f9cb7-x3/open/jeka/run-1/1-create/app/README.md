# Library API

REST API managing the books and loans of a library. Java 21, Spring Boot, JPA on an in-memory H2 database
(data is lost when the application stops).

| Request                                              | Success                | Errors                                                  |
|------------------------------------------------------|------------------------|---------------------------------------------------------|
| `POST /books` `{"title": "...", "author": "..."}`    | 201, the book          | 400 invalid title or author                             |
| `GET /books`                                         | 200, array of books    |                                                         |
| `GET /books/{id}`                                    | 200, the book          | 404 unknown book                                        |
| `POST /books/{id}/loans` `{"borrower": "..."}`       | 201, the loan          | 400 invalid borrower, 404 unknown book, 409 on loan     |
| `POST /loans/{id}/return`                            | 200, the loan          | 404 unknown loan, 409 already returned                  |

Texts must not be blank nor exceed 1000 characters.

## Build and run

Built with [JeKa](https://jeka.dev), which downloads the JDK if needed. `./jeka` works without installing JeKa.

```shell
./jeka project: build --clean   # run the tests and create the jar in jeka-output
./jeka project: runJar          # run the jar, on port 8080
```

More build commands and project conventions are in [AGENTS.md](AGENTS.md).
