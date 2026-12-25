# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build --clean                      # run the tests and create the jar
java -jar jeka-output/org.example.library.jar      # listen on port 8080 (or: ./jeka project: runJar)
```

| Request                   | Body                | Success | Errors        |
|---------------------------|---------------------|---------|---------------|
| `POST /books`             | `title`, `author`   | 201     | 400           |
| `GET /books`              |                     | 200     |               |
| `GET /books/{id}`         |                     | 200     | 404           |
| `GET /books/export`      |                     | 200     |               |
| `POST /books/import`     | CSV `title,author`  | 201     | 400           |
| `POST /books/{id}/loans`  | `borrower`          | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                     | 200     | 404, 409      |

Text fields are limited to 255 characters (400 beyond).

Export and import use `text/csv` in UTF-8. An import with an invalid line creates no book:

```shell
curl localhost:8080/books/export
curl -H "Content-Type: text/csv" --data-binary @books.csv localhost:8080/books/import
```

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
