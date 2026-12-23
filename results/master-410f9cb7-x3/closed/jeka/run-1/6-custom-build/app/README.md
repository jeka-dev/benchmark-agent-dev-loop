# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA on in-memory H2 (data is lost on stop).

```shell
./jeka project: build --clean          # run the tests, create the bootable jar in jeka-output
./jeka project: runJar                 # run it, on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201, book | 400, 422 |
| `GET /books` | | 200, books | |
| `GET /books/{id}` | | 200, book | 404 |
| `GET /books/export` | | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import` | `text/csv`: `title,author` | 201, `{"imported"}` | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201, loan | 400, 404, 409 already on loan or too many loans, 422 |
| `POST /loans/{id}/return` | | 200, loan | 404, 409 already returned |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}` | | 200, SVG icon, as `/icons/book.svg` | 404 |

- A missing or blank value gets 422; other invalid requests (malformed body, text longer than 255 characters) get 400.
- A borrower can have 3 books on loan at the same time. Names are compared ignoring case.
- The icons are the `book*.svg` of [Bootstrap Icons](https://icons.getbootstrap.com), downloaded by the build (`jeka-src/Custom.java`),
  so the first build needs an access to github.com.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
