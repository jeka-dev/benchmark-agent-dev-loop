# Library API

Spring Boot REST API to manage books and loans, on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build --clean     # run the tests and create the jar
java -jar jeka-output/work.jar    # start on http://localhost:8080 (Java 21)
```

`./jeka project: runJar` also starts it, without needing a Java installation.
The jar is named after the project directory.

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (CSV: `id,title,author,available`) | 200 | |
| `POST /books/import` (`text/csv` body: `title,author`) | 201 | 400 nothing is imported, 415 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |

Text fields are limited to 255 characters.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
