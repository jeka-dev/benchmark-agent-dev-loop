# Library API

REST API managing books and loans: Spring Boot 4, Java 21, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build                                # run the tests and create the jar
java -jar jeka-output/com.example.library.jar        # start on port 8080 (Java 21+)
./jeka project: runJar                               # same, with the JDK managed by JeKa
```

| Request | Success | Errors |
| :--- | :--- | :--- |
| `POST /books` `{"title", "author"}` | 201 | 400 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import`, `text/csv`: `title,author` | 201 `{"imported"}` | 400, nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |

Text values are limited to 255 characters (400 beyond).
CSV is UTF-8. Any invalid line makes the whole import fail.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
