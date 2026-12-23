# Library

REST API managing the books of a library and their loans: Java 21, Spring Boot, JPA on an in-memory H2 database.

```shell
./jeka project: build --clean                  # run the tests and create the jar
./jeka project: runJar                         # run it on port 8080
java -jar jeka-output/org.example.library.jar  # same, with your own Java 21
```

| Request                   | Body                                | Success | Errors             |
|---------------------------|-------------------------------------|---------|--------------------|
| `POST /books`             | `{"title": "...", "author": "..."}` | 201     | 400, 422           |
| `GET /books`              |                                     | 200     |                    |
| `GET /books/{id}`         |                                     | 200     | 404                |
| `GET /books/export`       |                                     | 200     |                    |
| `POST /books/import`      | CSV, see below                      | 201     | 400, 422           |
| `POST /books/{id}/loans`  | `{"borrower": "..."}`               | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                                     | 200     | 404, 409           |
| `GET /icons/{file}`       |                                     | 200     | 404                |

The export is CSV in UTF-8, with the columns `id,title,author,available`. The import takes a `text/csv` body whose first
line is `title,author`, and creates all its books, or none if one is invalid:

```shell
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

- 422: a value is missing or blank. 400: the request is invalid for another reason, such as malformed content or a text
  of more than 255 characters.
- 409: the book is already on loan, the loan already returned, or the borrower already has 3 books on loan. Borrower
  names are compared ignoring case.

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com), such as `/icons/book.svg`.
`/icons/index.json` lists their names. The build downloads them and embeds them in the jar, see `jeka-src/Custom.java`:
the first build needs access to GitHub.

The data is lost when the application stops.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
