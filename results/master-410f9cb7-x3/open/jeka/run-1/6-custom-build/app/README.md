# Library API

REST API managing the books and loans of a library. Java 21, Spring Boot, JPA on an in-memory H2 database
(data is lost when the application stops).

| Request                                              | Success                | Errors                                                  |
|------------------------------------------------------|------------------------|---------------------------------------------------------|
| `POST /books` `{"title": "...", "author": "..."}`    | 201, the book          | 422 missing title or author                            |
| `GET /books`                                         | 200, array of books    |                                                         |
| `GET /books/{id}`                                    | 200, the book          | 404 unknown book                                        |
| `POST /books/{id}/loans` `{"borrower": "..."}`       | 201, the loan          | 422 missing borrower, 404 unknown book, 409 on loan or borrower at the limit |
| `POST /loans/{id}/return`                            | 200, the loan          | 404 unknown loan, 409 already returned                  |
| `GET /books/export`                                  | 200, books as CSV      |                                                         |
| `POST /books/import` CSV body                        | 201, `{"imported": n}` | 422 missing title or author, 400 invalid CSV; nothing is imported |
| `GET /icons/index.json`                              | 200, names of the icons |                                                        |
| `GET /icons/{name}`, as `/icons/book.svg`            | 200, the SVG icon      | 404 unknown icon                                        |

A missing or blank text is refused with 422, a text over 1000 characters or a malformed body with 400.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.

CSV is `text/csv` in UTF-8. The export starts with the line `id,title,author,available`, the import with
`title,author`:

```shell
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

## Build and run

Built with [JeKa](https://jeka.dev), which downloads the JDK if needed. `./jeka` works without installing JeKa.

```shell
./jeka project: build --clean   # run the tests and create the jar in jeka-output
./jeka project: runJar          # run the jar, on port 8080
```

More build commands and project conventions are in [AGENTS.md](AGENTS.md).

The build downloads [Bootstrap Icons](https://icons.getbootstrap.com), checks its SHA-256, and embeds its `book*.svg`
icons in the jar with their `index.json`: see `jeka-src/Custom.java`. The archive is kept in `.jeka-work`, so only the
first build needs to download it.
