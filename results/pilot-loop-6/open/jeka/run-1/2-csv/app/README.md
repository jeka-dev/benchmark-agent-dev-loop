# Library API

Spring Boot REST API managing books and loans, stored with JPA in an in-memory H2 database (data is lost on restart).
Built with [JeKa](https://jeka.dev) and Java 21; more build commands in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build                          # compile, run the tests, create the jar
java -jar jeka-output/com.example.library.jar  # run on port 8080 (or: ./jeka project: runJar)
```

| Request                    | Body                | Success | Errors        |
|----------------------------|---------------------|---------|---------------|
| `POST /books`              | `{"title","author"}` | 201     | 400           |
| `GET /books`               |                     | 200     |               |
| `GET /books/{id}`          |                     | 200     | 404           |
| `POST /books/{id}/loans`   | `{"borrower"}`      | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                     | 200     | 404, 409      |
| `GET /books/export`        |                     | 200     |               |
| `POST /books/import`       | CSV: `title,author` | 201     | 400           |

Export and import use `text/csv` in UTF-8. An import creates all the books, or none if any line is invalid:

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```
