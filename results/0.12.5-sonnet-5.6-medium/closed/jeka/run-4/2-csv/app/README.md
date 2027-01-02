# Library API

Spring Boot REST API for books and loans, on an in-memory H2 database (data is lost on restart). Java 21.

```shell
jeka project: build --clean   # run the tests and create jeka-output/work.jar
jeka project: runJar          # run it on port 8080 (or: java -jar jeka-output/work.jar)
```

| Request                   | Body                  | Success | Errors        |
|---------------------------|-----------------------|---------|---------------|
| `POST /books`             | `{"title", "author"}` | 201     | 400           |
| `GET /books`              |                       | 200     |               |
| `GET /books/export`       |                       | 200     |               |
| `POST /books/import`      | CSV `title,author`    | 201     | 400, 415      |
| `GET /books/{id}`         |                       | 200     | 404           |
| `POST /books/{id}/loans`  | `{"borrower"}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409      |

CSV is UTF-8 (an import may declare another charset in its `Content-Type`). An import is all or nothing: a wrong
header, a blank value, an empty line or a line without exactly two values gives a 400.

Title, author and borrower are limited to 255 characters (400 beyond).

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
