# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database. The build needs no installed JDK or
build tool: `./jeka` downloads JeKa and Java 21 if needed.

```shell
./jeka project: build --clean                   # test and create the runnable jar
java -jar jeka-output/com.example.library.jar   # needs Java 21+, listens on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201, book | 400 |
| `GET /books` | 200, books | |
| `GET /books/{id}` | 200, book | 404 |
| `GET /books/export` | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import` `text/csv`: `title,author` | 201, `{"imported"}` | 400, nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201, loan | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | 200, loan | 404, 409 already returned |

Build conventions are in [AGENTS.md](AGENTS.md).
