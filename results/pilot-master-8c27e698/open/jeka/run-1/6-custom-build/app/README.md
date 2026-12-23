# Library API

REST API managing books and loans. Spring Boot, JPA and an in-memory H2 database, on Java 21.
Responses are DTOs, mapped from the JPA entities by [MapStruct](https://mapstruct.org) (`BookMapper`, `LoanMapper`).

```shell
./jeka project: build --clean        # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar    # listens on port 8080
```

`./jeka project: runJar` runs the jar with the JDK managed by JeKa, if Java 21 is not installed.

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `title`, `author` | 201 | 422, 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, CSV `id,title,author,available` | |
| `POST /books/import` | CSV `title,author` | 201 | 422, 400: nothing is imported |
| `POST /books/{id}/loans` | `borrower` | 201 | 422, 400, 404, 409 already on loan or loan limit reached |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}` | | 200, SVG | 404 |

A missing or blank value gets 422. Other invalid input gets 400: malformed JSON or CSV, or texts over 255 characters.

A borrower can have 3 books on loan at the same time. Names are compared ignoring case.

Data is lost when the application stops.

CSV is UTF-8, sent and received as `text/csv`:

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3 (MIT license). The build
downloads them once, in `.jeka-work`, so the first build needs access to GitHub: see `jeka-src/Custom.java`.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
