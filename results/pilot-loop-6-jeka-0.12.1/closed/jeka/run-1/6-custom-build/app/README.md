# Library

REST API to manage books and loans: Spring Boot, JPA, in-memory H2 (data is lost on shutdown), Java 21.

Built with [JeKa](https://jeka.dev), which downloads the JDK if needed. `./jeka` works without installing anything.

```shell
./jeka project: build                         # run the tests and create the jar
java -jar jeka-output/com.example.library.jar # run on port 8080, needs Java 21+
./jeka project: runJar                        # same, with the JDK of the build
```

| Request                                        | Success | Errors             |
|------------------------------------------------|---------|--------------------|
| `POST /books` `{"title", "author"}`            | 201     | 400, 422           |
| `GET /books`                                   | 200     |                    |
| `GET /books/export` (CSV)                      | 200     |                    |
| `POST /books/import` (CSV)                     | 201     | 400, 422           |
| `GET /books/{id}`                              | 200     | 404                |
| `POST /books/{id}/loans` `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`                      | 200     | 404, 409           |
| `GET /icons/index.json`                        | 200     |                    |
| `GET /icons/{name}`, e.g. `/icons/book.svg`    | 200     | 404                |

A missing or blank value gives 422, any other invalid content 400. A borrower can have at most 3 books on loan at the
same time (409 beyond); names are compared ignoring case.

The CSV export has the columns `id,title,author,available`. The import expects `title,author` as first line, in UTF-8, and
imports all the books or none:

```shell
curl localhost:8080/books/export
curl -H "Content-Type: text/csv" --data-binary @books.csv localhost:8080/books/import
```

The build downloads the icons from [Bootstrap Icons](https://icons.getbootstrap.com), verifies the archive, and embeds the
`book*.svg` files with their index in the jar: see [IconsKBean](jeka-src/IconsKBean.java). The archive is cached in
`.jeka-work`.

Text fields are limited to 255 characters (400 beyond). More build commands are in [AGENTS.md](AGENTS.md).
