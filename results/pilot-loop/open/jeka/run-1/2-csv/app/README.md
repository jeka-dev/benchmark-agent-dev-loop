# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on shutdown).

Built with [JeKa](https://jeka.dev) on Java 21. Without JeKa installed, use the `./jeka` script (`.\jeka.ps1` on
Windows) instead of `jeka`.

```shell
jeka project: build                             # run the tests, then create the jar
java -jar jeka-output/com.example.library.jar  # listen on port 8080
```

| Request                    | Success | Errors        |
|----------------------------|---------|---------------|
| `POST /books`              | 201     | 400           |
| `GET /books`               | 200     |               |
| `GET /books/{id}`          | 200     | 404           |
| `GET /books/export`        | 200     |               |
| `POST /books/import`       | 201     | 400           |
| `POST /books/{id}/loans`   | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  | 200     | 404, 409      |

Export and import use `text/csv`, in UTF-8. The exported columns are `id,title,author,available`; an imported file has
the columns `title,author`, with that header as first line, and is rejected as a whole if any line is invalid.

```shell
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

Titles, authors and borrowers are limited to 255 characters (400 beyond).

More build commands are in [AGENTS.md](AGENTS.md).
