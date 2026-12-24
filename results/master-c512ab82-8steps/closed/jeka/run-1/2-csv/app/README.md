# Library

REST API to manage books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database.

Built with [JeKa](https://jeka.dev). More build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar  # run on port 8080 (or: ./jeka project: runJar)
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

The export is a UTF-8 CSV file with the columns `id,title,author,available`. The import takes a UTF-8 `text/csv` body
whose first line is `title,author`, and creates all the books or none:

```shell
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

Text fields are limited to 255 characters. Data is lost when the application stops.
