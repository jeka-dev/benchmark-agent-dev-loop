# Library API

REST API managing books and loans. Spring Boot 4, JPA, in-memory H2 database, Java 21.

Built with [JeKa](https://jeka.dev). `./jeka` (or `jeka.ps1` on Windows) downloads JeKa and the JDK if needed.

```shell
./jeka project: build     # run the tests and create the jar
./jeka project: runJar    # run it on port 8080
```

The runnable jar is `jeka-output/com.example.library.jar`: `java -jar jeka-output/com.example.library.jar`.

| Request                                               | Success | Errors                                                       |
|-------------------------------------------------------|---------|--------------------------------------------------------------|
| `POST /books` `{"title": "...", "author": "..."}`     | 201     | 400 invalid title or author                                  |
| `GET /books`                                          | 200     |                                                              |
| `GET /books/{id}`                                     | 200     | 404 unknown book                                             |
| `POST /books/{id}/loans` `{"borrower": "..."}`        | 201     | 400 invalid borrower, 404 unknown book, 409 already on loan  |
| `POST /loans/{id}/return`                             | 200     | 404 unknown loan, 409 already returned                       |

Texts are mandatory and limited to 255 characters. The data is lost when the application stops.

More build commands and project conventions are in [AGENTS.md](AGENTS.md).
