# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on shutdown).

Built with [JeKa](https://jeka.dev) on Java 21. Without JeKa installed, use the `./jeka` script (`.\jeka.ps1` on
Windows) instead of `jeka`.

```shell
jeka project: build                             # run the tests, then create the jar
java -jar jeka-output/com.example.library.jar  # listen on port 8080
```

| Request                    | Success | Errors             |
|----------------------------|---------|--------------------|
| `POST /books`              | 201     | 400, 422           |
| `GET /books`               | 200     |                    |
| `GET /books/{id}`          | 200     | 404                |
| `GET /books/export`        | 200     |                    |
| `POST /books/import`       | 201     | 400, 422           |
| `POST /books/{id}/loans`   | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  | 200     | 404, 409           |

Export and import use `text/csv`, in UTF-8. The exported columns are `id,title,author,available`; an imported file has
the columns `title,author`, with that header as first line, and is rejected as a whole if any line is invalid.

```shell
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

A missing or blank title, author or borrower gets a 422. Other invalid input gets a 400: malformed JSON or CSV, values
over 255 characters.

A borrower can have at most 3 books on loan at the same time; a further loan gets a 409. Borrower names are compared
ignoring case.

More build commands are in [AGENTS.md](AGENTS.md).
