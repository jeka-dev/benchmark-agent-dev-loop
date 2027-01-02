# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev) and Java 21; see [AGENTS.md](AGENTS.md) for all build commands.

```shell
./jeka project: build --clean   # run the tests and create jeka-output/work.jar
java -jar jeka-output/work.jar  # listen on port 8080
```

| Request                                               | Success | Errors        |
|-------------------------------------------------------|---------|---------------|
| `POST /books` `{"title": "...", "author": "..."}`     | 201     | 400           |
| `GET /books`                                          | 200     |               |
| `GET /books/{id}`                                     | 200     | 404           |
| `GET /books/export` (CSV)                             | 200     |               |
| `POST /books/import` (`text/csv`, `title,author`)     | 201     | 400           |
| `POST /books/{id}/loans` `{"borrower": "..."}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`                             | 200     | 404, 409      |

`title`, `author` and `borrower` are limited to 255 characters (400 beyond).

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

An import creates all the books of the file, or none if a line is invalid. Empty lines are ignored.
