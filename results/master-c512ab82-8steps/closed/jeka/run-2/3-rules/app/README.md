# Library API

Spring Boot REST API managing books and loans, with JPA on an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev) and Java 21. More build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean   # run the tests and create the jar
./jeka project: runJar          # run it on http://localhost:8080
```

The jar is `jeka-output/com.example.library.jar`, also runnable with `java -jar` (Java 21+).

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201, `{"imported"}` | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 already on loan or 3 books already borrowed, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |

A missing or blank title, author or borrower gets a 422. Other invalid requests get a 400: malformed JSON or CSV, or a
value longer than 255 characters.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.

CSV files are UTF-8 encoded. The import skips empty lines.
