# Library API

Spring Boot REST API to manage books and loans, stored in an in-memory H2 database (data is lost on shutdown).
Java 21, built with [JeKa](https://jeka.dev). `./jeka` downloads JeKa and the JDK if they are missing.

```shell
./jeka project: build --clean                  # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar  # run it, on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201, the book | 422 |
| `GET /books` | 200, all the books | |
| `GET /books/{id}` | 200, the book | 404 |
| `GET /books/export` | 200, all the books as `text/csv`: `id,title,author,available` | |
| `POST /books/import` `text/csv`: `title,author` | 201, `{"imported": <count>}` | 422, nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201, the loan | 404, 409 already on loan or borrower at the limit, 422 |
| `POST /loans/{id}/return` | 200, the loan | 404, 409 already returned |
| `GET /icons/index.json` | 200, the names of the icons | |
| `GET /icons/{name}` | 200, the SVG icon, e.g. `book.svg` | 404 |

A missing or blank value gets 422. Other invalid requests get 400: malformed JSON or CSV, or a text over 1000 characters.
A borrower can have 3 books on loan at the same time. Borrower names are compared ignoring case.
CSV is UTF-8 (an import can declare another charset in its `Content-Type`). Empty lines are ignored on import.

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com). The build downloads them, checks
their SHA-256 and embeds them in the jar: see `jeka-src/Custom.java`.

More build commands are in [AGENTS.md](AGENTS.md).
