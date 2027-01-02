# Library API

Spring Boot REST API managing books and loans, with JPA on an in-memory H2 database (data is lost on restart).
Java 21, built with [JeKa](https://jeka.dev).

```shell
jeka project: test pack                    # run the tests, create the jar
java -jar jeka-output/com.example.library.jar   # listens on port 8080
```

Without a local Java installation, `jeka -p` runs the built jar with the JDK that JeKa downloaded.

| Method and path            | Body              | Success | Errors   |
|----------------------------|-------------------|---------|----------|
| `POST /books`              | `title`, `author` | 201     | 400, 422 |
| `GET /books`               |                   | 200     |          |
| `GET /books/export`        |                   | 200     |          |
| `POST /books/import`       | CSV `title,author` | 201    | 400, 422 |
| `GET /books/{id}`          |                   | 200     | 404      |
| `POST /books/{id}/loans`   | `borrower`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                   | 200     | 404, 409 |

`title`, `author` and `borrower` must be non-blank (422 otherwise) and at most 255 characters (400 otherwise).

A borrower, compared ignoring case, can have at most 3 books on loan at a time (409 beyond).

CSV files are UTF-8 (`text/csv`). An import is all or nothing, and blank lines are skipped.

Build conventions are in [AGENTS.md](AGENTS.md).
