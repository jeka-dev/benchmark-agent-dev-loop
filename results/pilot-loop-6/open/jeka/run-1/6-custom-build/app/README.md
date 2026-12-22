# Library API

Spring Boot REST API managing books and loans, stored with JPA in an in-memory H2 database (data is lost on restart).
Built with [JeKa](https://jeka.dev) and Java 21; more build commands in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build                          # compile, run the tests, create the jar
java -jar jeka-output/com.example.library.jar  # run on port 8080 (or: ./jeka project: runJar)
```

| Request                    | Body                | Success | Errors        |
|----------------------------|---------------------|---------|---------------|
| `POST /books`              | `{"title","author"}` | 201     | 400, 422      |
| `GET /books`               |                     | 200     |               |
| `GET /books/{id}`          |                     | 200     | 404           |
| `POST /books/{id}/loans`   | `{"borrower"}`      | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                     | 200     | 404, 409      |
| `GET /books/export`        |                     | 200     |               |
| `POST /books/import`       | CSV: `title,author` | 201     | 400, 422      |
| `GET /icons/index.json`    |                     | 200     |               |
| `GET /icons/{name}.svg`    |                     | 200     | 404           |

A missing or blank value gives 422; other invalid requests, such as malformed JSON or CSV, give 400.

A borrower can have at most 3 books on loan at the same time, whatever the case of the name: a further loan gives 409.

Export and import use `text/csv` in UTF-8. An import creates all the books, or none if any line is invalid:

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

The icons whose name starts with `book` come from [Bootstrap Icons](https://icons.getbootstrap.com). The build
downloads them, checks the SHA-256 of the archive and generates `index.json`: see [Icons.java](jeka-src/Icons.java).
The archive is kept in `.jeka-work/downloads` for the next builds.
