# Library

REST API to manage the books and loans of a library. Spring Boot, JPA, in-memory H2 database, Java 21.

```shell
./jeka project: build --clean                      # run the tests and create the jar
java -jar jeka-output/com.example.library.jar      # run it on http://localhost:8080 (needs Java 21)
./jeka project: runJar                             # or run it with the JDK managed by JeKa
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201, book | 400, 422 |
| `GET /books` | | 200, array of books | |
| `GET /books/{id}` | | 200, book | 404 |
| `GET /books/export` | | 200, CSV `id,title,author,available` | |
| `POST /books/import` | CSV `title,author` (`Content-Type: text/csv`) | 201, `{"imported"}` | 400, 422 (nothing is imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201, loan | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200, loan | 404, 409 |
| `GET /icons/index.json` | | 200, array of icon file names | |
| `GET /icons/{name}`, such as `book.svg` | | 200, SVG icon | 404 |

- 422: a value is missing or blank. 400: the request is invalid otherwise, such as a text over 255 characters.
- A borrower can have 3 books on loan at the same time (409 beyond). Names are compared ignoring case.
- Data is lost when the application stops.

Responses are DTOs, mapped from the JPA entities by MapStruct. The build generates the mapper implementations in
`jeka-output/generated-sources`.

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com). The `generate-icons` task of the
build (`jeka-src/Custom.java`) downloads them, checks the SHA-256 of the archive and embeds them in the jar. The archive is
kept in `.jeka-work`, so only the first build needs to download it.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
