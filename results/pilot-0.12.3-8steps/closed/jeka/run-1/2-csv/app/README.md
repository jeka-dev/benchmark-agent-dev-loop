# Library API

REST API managing books and loans. Spring Boot, JPA, in-memory H2 (data is lost on shutdown), Java 21.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar  # needs Java 21+; or './jeka project: runJar'
```

The application listens on port 8080.

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import` | `text/csv`: `title,author` | 201, `{"imported"}` | 400 invalid line, nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |

Text fields are limited to 255 characters (400 beyond).

CSV is UTF-8, with the header as first line. The import skips empty lines.
