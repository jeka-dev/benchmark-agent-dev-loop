# library

REST API to manage a library (books and loans): Spring Boot, JPA, in-memory H2, Java 21.

```shell
jeka project: build --clean                        # run the tests, create the jar
java -jar jeka-output/com.example.library.jar      # listens on port 8080
```

| Method and path            | Body                  | Success | Errors   |
|----------------------------|-----------------------|---------|----------|
| `POST /books`              | `{"title", "author"}` | 201     | 400      |
| `GET /books`               |                       | 200     |          |
| `GET /books/export`        |                       | 200 (CSV) |        |
| `POST /books/import`       | CSV `title,author`    | 201     | 400, 415 |
| `GET /books/{id}`          |                       | 200     | 404      |
| `POST /books/{id}/loans`   | `{"borrower"}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                       | 200     | 404, 409 |

Title, author and borrower are limited to 255 characters. The CSV import creates either all the books or none. Data is lost when the application stops.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
