# Library API

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

REST API managing books and loans: Spring Boot, JPA, in-memory H2 (data is lost on stop). Requires no preinstalled
JDK: JeKa downloads Java 21.

```shell
./jeka project: build --clean        # run the tests, create jeka-output/library.jar
java -jar jeka-output/library.jar    # listen on port 8080
```

| Request                    | Body                | Success | Errors        |
|----------------------------|---------------------|---------|---------------|
| `POST /books`              | `title`, `author`   | 201     | 400           |
| `GET /books`               |                     | 200     |               |
| `GET /books/{id}`          |                     | 200     | 404           |
| `GET /books/export`        |                     | 200     |               |
| `POST /books/import`       | CSV                 | 201     | 400           |
| `POST /books/{id}/loans`   | `borrower`          | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                     | 200     | 404, 409      |

The export is a UTF-8 `text/csv` file: `id,title,author,available`. The import takes a `text/csv` body starting with the
line `title,author`, in UTF-8 unless the `Content-Type` says otherwise, and creates all the books or none.

Text fields are limited to 255 characters (400 beyond).
