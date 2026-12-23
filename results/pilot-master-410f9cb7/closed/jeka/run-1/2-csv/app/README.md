# Library

REST API managing the books of a library and their loans: Java 21, Spring Boot, JPA on an in-memory H2 database.

```shell
./jeka project: build --clean                  # run the tests and create the jar
./jeka project: runJar                         # run it on port 8080
java -jar jeka-output/org.example.library.jar  # same, with your own Java 21
```

| Request                   | Body                                | Success | Errors        |
|---------------------------|-------------------------------------|---------|---------------|
| `POST /books`             | `{"title": "...", "author": "..."}` | 201     | 400           |
| `GET /books`              |                                     | 200     |               |
| `GET /books/{id}`         |                                     | 200     | 404           |
| `GET /books/export`       |                                     | 200     |               |
| `POST /books/import`      | CSV, see below                      | 201     | 400           |
| `POST /books/{id}/loans`  | `{"borrower": "..."}`               | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                                     | 200     | 404, 409      |

The export is CSV in UTF-8, with the columns `id,title,author,available`. The import takes a `text/csv` body whose first
line is `title,author`, and creates all its books, or none if one is invalid:

```shell
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

Text fields are limited to 255 characters. The data is lost when the application stops.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
