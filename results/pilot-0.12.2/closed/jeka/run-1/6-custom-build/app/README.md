# Library API

REST API managing books and loans: Spring Boot 4, Java 21, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build                                # run the tests and create the jar
java -jar jeka-output/com.example.library.jar        # start on port 8080 (Java 21+)
./jeka project: runJar                               # same, with the JDK managed by JeKa
```

| Request | Success | Errors |
| :--- | :--- | :--- |
| `POST /books` `{"title", "author"}` | 201 | 422 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import`, `text/csv`: `title,author` | 201 `{"imported"}` | 422, nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 404, 409 already on loan or borrower has 3 loans, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |
| `GET /icons/index.json` | 200, names of the icons | |
| `GET /icons/{name}`, such as `book.svg` | 200 | 404 |

422: a value is missing or blank. 400: any other invalid request, such as malformed JSON or CSV, or a text value over
255 characters.

A borrower can have 3 books on loan at the same time. Borrower names are compared ignoring case.
CSV is UTF-8. Any invalid line makes the whole import fail.

The icons come from [Bootstrap Icons](https://icons.getbootstrap.com). `jeka-src/Custom.java` downloads them during the build, checks
the SHA-256 of the archive, and embeds them in the jar. The first build needs access to github.com; the archive is then
kept in `.jeka-work`.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
