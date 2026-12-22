# Library API

Spring Boot REST API managing books and loans, stored with JPA in an in-memory H2 database (data is lost on restart).

Java 21, built with [JeKa](https://jeka.dev). `./jeka` downloads the JDK and JeKa if they are missing.

```shell
./jeka project: test pack     # run the tests, then create the runnable jar in jeka-output/
./jeka -p                     # run the application on port 8080
```

| Request                                        | Success | Errors                                                  |
|------------------------------------------------|---------|---------------------------------------------------------|
| `POST /books` `{"title": "", "author": ""}`    | 201     | 400, 422                                                |
| `GET /books`                                   | 200     |                                                         |
| `GET /books/{id}`                              | 200     | 404 unknown book                                        |
| `GET /books/export`                            | 200     |                                                         |
| `POST /books/import` (CSV body)                | 201     | 400, 422: nothing is imported                           |
| `POST /books/{id}/loans` `{"borrower": ""}`    | 201     | 400, 422, 404 unknown book, 409 on loan or loan limit   |
| `POST /loans/{id}/return`                      | 200     | 404 unknown loan, 409 already returned                  |

A missing or blank value is a 422. Any other invalid content is a 400: malformed JSON or CSV, or a text over
255 characters.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.

CSV is exchanged as `text/csv` in UTF-8. The export starts with the line `id,title,author,available`, and the import
must start with the line `title,author`:

```shell
curl localhost:8080/books/export
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @books.csv
```

The build downloads [Bootstrap Icons](https://icons.getbootstrap.com), checks the archive, and embeds the `book*.svg`
icons (see [IconsKBean](jeka-src/IconsKBean.java)). They are served under `/icons`: `GET /icons/book.svg` for instance,
and `GET /icons/index.json` for the list of names. The archive is cached, so only the first build downloads it.

More build commands are in [AGENTS.md](AGENTS.md).
