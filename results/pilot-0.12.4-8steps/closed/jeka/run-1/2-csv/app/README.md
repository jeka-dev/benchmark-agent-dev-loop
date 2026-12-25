# Library

REST API to manage a library (books and loans): Spring Boot, JPA, in-memory H2 database, Java 21.
Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                    # run the tests and create the jar
java -jar jeka-output/com.example.library.jar    # run on port 8080 (requires Java 21)
```

| Request                    | Body                | Success | Errors        |
|----------------------------|---------------------|---------|---------------|
| `POST /books`              | `{title, author}`   | 201     | 400           |
| `GET /books`               |                     | 200     |               |
| `GET /books/{id}`          |                     | 200     | 404           |
| `GET /books/export`        |                     | 200 CSV |               |
| `POST /books/import`       | CSV: `title,author` | 201     | 400           |
| `POST /books/{id}/loans`   | `{borrower}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                     | 200     | 404, 409      |
