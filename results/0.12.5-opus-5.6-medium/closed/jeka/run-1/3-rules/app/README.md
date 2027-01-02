# Library API

Spring Boot REST API managing books and loans, stored with JPA in an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev) and Java 21; `./jeka` downloads both.

```shell
./jeka project: build --clean                 # run the tests and create the jar
java -jar jeka-output/com.example.library.jar # run on port 8080 (or: ./jeka project: runJar)
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` with `id,title,author,available` | |
| `POST /books/import` | `text/csv` with `title,author` | 201 | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower limit reached, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |

A missing or blank value gives 422; malformed requests and values over 255 characters give 400.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.
