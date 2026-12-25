# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA, in-memory H2 (data is lost on shutdown).

```shell
./jeka project: build --clean                      # run the tests and create the jar
java -jar jeka-output/org.example.library.jar      # listen on http://localhost:8080
```

| Request                   | Body                  | Success | Errors        |
|---------------------------|-----------------------|---------|---------------|
| `POST /books`             | `title`, `author`     | 201     | 400           |
| `GET /books`              |                       | 200     |               |
| `GET /books/{id}`         |                       | 200     | 404           |
| `GET /books/export`       |                       | 200     |               |
| `POST /books/import`      | CSV: `title,author`   | 201     | 400           |
| `POST /books/{id}/loans`  | `borrower`            | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409      |

Text fields are limited to 255 characters.
An import is all or nothing: one invalid line rejects the whole file.

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
