# Library API

Spring Boot REST API to manage books and loans, stored in an in-memory H2 database (data is lost on shutdown).
Java 21, built with [JeKa](https://jeka.dev). `./jeka` downloads JeKa and the JDK if they are missing.

```shell
./jeka project: build --clean                  # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar  # run it, on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201, the book | 400 |
| `GET /books` | 200, all the books | |
| `GET /books/{id}` | 200, the book | 404 |
| `GET /books/export` | 200, all the books as `text/csv`: `id,title,author,available` | |
| `POST /books/import` `text/csv`: `title,author` | 201, `{"imported": <count>}` | 400, nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201, the loan | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | 200, the loan | 404, 409 already returned |

Texts are limited to 1000 characters (400 beyond).
CSV is UTF-8 (an import can declare another charset in its `Content-Type`). Empty lines are ignored on import.

More build commands are in [AGENTS.md](AGENTS.md).
