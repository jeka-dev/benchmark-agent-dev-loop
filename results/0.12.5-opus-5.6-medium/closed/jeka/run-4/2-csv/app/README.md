# Library API

Spring Boot REST API managing books and loans, with JPA on an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev); more build commands are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                   # run the tests and create the jar
java -jar jeka-output/org.example.library.jar   # start on port 8080 (Java 21)
./jeka project: runJar                          # same, with the JDK downloaded by JeKa
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201 | 400 (nothing is imported) |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |

Text fields are limited to 255 characters (400 beyond).
