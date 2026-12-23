# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA on in-memory H2 (data is lost on stop).

```shell
./jeka project: build --clean          # run the tests, create the bootable jar in jeka-output
./jeka project: runJar                 # run it, on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201, book | 400 |
| `GET /books` | | 200, books | |
| `GET /books/{id}` | | 200, book | 404 |
| `GET /books/export` | | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import` | `text/csv`: `title,author` | 201, `{"imported"}` | 400, nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201, loan | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | | 200, loan | 404, 409 already returned |

Text fields are limited to 255 characters (400 beyond).

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
