# Library API

REST API managing books and loans. Spring Boot 4, JPA, in-memory H2 database, Java 21.

Built with [JeKa](https://jeka.dev). `./jeka` (or `jeka.ps1` on Windows) downloads JeKa and the JDK if needed.

```shell
./jeka project: build     # run the tests and create the jar
./jeka project: runJar    # run it on port 8080
```

The runnable jar is `jeka-output/com.example.library.jar`: `java -jar jeka-output/com.example.library.jar`.

| Request                                               | Success | Errors                                                       |
|-------------------------------------------------------|---------|--------------------------------------------------------------|
| `POST /books` `{"title": "...", "author": "..."}`     | 201     | 422 missing title or author                                  |
| `GET /books`                                          | 200     |                                                              |
| `GET /books/{id}`                                     | 200     | 404 unknown book                                             |
| `GET /books/export`                                   | 200     |                                                              |
| `POST /books/import` (`text/csv`)                     | 201     | 422 missing title or author, 400 invalid CSV                 |
| `POST /books/{id}/loans` `{"borrower": "..."}`        | 201     | 422 missing borrower, 404 unknown book, 409 already on loan or too many loans |
| `POST /loans/{id}/return`                             | 200     | 404 unknown loan, 409 already returned                       |
| `GET /icons/index.json`                               | 200     |                                                              |
| `GET /icons/{file name}`, as `/icons/book.svg`       | 200     | 404 unknown icon                                             |

The export is a CSV file with the columns `id,title,author,available`. The import expects the columns `title,author`, header
included, in UTF-8 unless the `Content-Type` gives another charset:

```shell
curl -H "Content-Type: text/csv" --data-binary @books.csv localhost:8080/books/import
```

If any line is invalid, nothing is imported.

A missing or blank value gives 422. Other invalid requests give 400, as malformed JSON or texts over 255 characters.

A borrower can have up to 3 books on loan at the same time. Borrower names are compared ignoring case.

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com). The build downloads them, checks
their SHA-256 and embeds them in the jar: see [jeka-src/Icons.java](jeka-src/Icons.java). The first build needs network access
to GitHub.

The data is lost when the application stops.

More build commands and project conventions are in [AGENTS.md](AGENTS.md).
