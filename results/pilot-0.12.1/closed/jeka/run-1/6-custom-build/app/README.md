# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database. The build needs no installed JDK or
build tool: `./jeka` downloads JeKa and Java 21 if needed.

```shell
./jeka project: build --clean                   # test and create the runnable jar
java -jar jeka-output/com.example.library.jar   # needs Java 21+, listens on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201, book | 422 |
| `GET /books` | 200, books | |
| `GET /books/{id}` | 200, book | 404 |
| `GET /books/export` | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import` `text/csv`: `title,author` | 201, `{"imported"}` | 400, 422, nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201, loan | 404, 422, 409 already on loan or 3 loans reached |
| `POST /loans/{id}/return` | 200, loan | 404, 409 already returned |
| `GET /icons/{name}.svg` | 200, icon | 404 |
| `GET /icons/index.json` | 200, names of the icons | |

A missing or blank value gets 422; any other invalid request, such as malformed JSON or CSV or a value over 255
characters, gets 400. A borrower can have 3 books on loan at the same time; names are compared ignoring case.

The icons are those of [Bootstrap Icons](https://icons.getbootstrap.com) whose name starts with `book`. The build downloads
them and generates their index: see [Icons.java](jeka-src/Icons.java).

Build conventions are in [AGENTS.md](AGENTS.md).
