# Library

REST API to manage the books and loans of a library: Spring Boot, JPA and an in-memory H2 database, on Java 21.

Built with [JeKa](https://jeka.dev). `./jeka` needs no install: it downloads JeKa and the JDK if needed.

```shell
./jeka project: build --clean                 # run the tests and create the jar
java -jar jeka-output/com.example.library.jar  # run it on port 8080 (or: ./jeka project: runJar)
```

| Request                   | Body              | Success | Errors                                                          |
|---------------------------|-------------------|---------|-----------------------------------------------------------------|
| `POST /books`             | `title`, `author` | 201     | 422 missing or blank field                                      |
| `GET /books`              |                   | 200     |                                                                 |
| `GET /books/{id}`         |                   | 200     | 404 unknown book                                                |
| `POST /books/{id}/loans`  | `borrower`        | 201     | 422 missing or blank borrower, 404 unknown book, 409 (see below) |
| `GET /books/export`       |                   | 200     |                                                                 |
| `POST /books/import`      | CSV               | 201     | 400 invalid CSV, 422 missing or blank value: nothing imported     |
| `POST /loans/{id}/return` |                   | 200     | 404 unknown loan, 409 already returned                          |
| `GET /icons/index.json`   |                   | 200     |                                                                 |
| `GET /icons/{name}`       |                   | 200     | 404 unknown icon                                                |

The export is `text/csv` in UTF-8, with the columns `id,title,author,available`. The import takes a `text/csv` body whose
first line is `title,author`:

```shell
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

Borrowing gets 409 when the book is already on loan, or when the borrower already has 3 books on loan (names are compared
ignoring case).

Malformed requests get 400, as well as text fields over 255 characters. Data is lost when the application stops.

The API returns DTOs, mapped from the JPA entities by [MapStruct](https://mapstruct.org). The build generates the mappers in
`jeka-output/generated-sources`.

The build downloads the `book*.svg` files of [Bootstrap Icons](https://github.com/twbs/icons), checks the SHA-256 of the archive
and embeds them in the jar with their index: see [jeka-src/Custom.java](jeka-src/Custom.java). The archive is downloaded once,
in `.jeka-work`.

Other build commands and project conventions are in [AGENTS.md](AGENTS.md).
