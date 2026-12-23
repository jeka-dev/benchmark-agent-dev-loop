# Library

REST API to manage books and loans: Spring Boot, JPA, in-memory H2, Java 21. Built with [JeKa](https://jeka.dev).

```shell
./jeka project: build --clean   # run the tests and create the jar
./jeka project: runJar          # run it on http://localhost:8080
```

`./jeka` downloads JeKa and the JDK if needed. The jar is `jeka-output/org.example.library.jar`, also runnable
with `java -jar` on Java 21+.

| Request                                       | Success | Errors             |
|-----------------------------------------------|---------|--------------------|
| `POST /books` `{"title": "", "author": ""}`   | 201     | 400, 422           |
| `GET /books`                                  | 200     |                    |
| `GET /books/{id}`                             | 200     | 404                |
| `POST /books/{id}/loans` `{"borrower": ""}`   | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`                     | 200     | 404, 409           |
| `GET /books/export` (CSV)                     | 200     |                    |
| `POST /books/import` (CSV)                    | 201     | 400, 422           |
| `GET /icons/{name}.svg`                       | 200     | 404                |
| `GET /icons/index.json`                       | 200     |                    |

A missing or blank value gets 422; a request invalid otherwise (malformed, value over 255 characters...) gets 400.
A borrower can have 3 books on loan at the same time, names being compared ignoring case: a further loan gets 409.

The export has the columns `id,title,author,available`. The import takes a `text/csv` body, in UTF-8 unless its
`Content-Type` gives another charset, whose first line is `title,author`. It creates all the books or, if any line is
invalid, none:

```shell
curl -H "Content-Type: text/csv" --data-binary @books.csv http://localhost:8080/books/import
```

The icons are the `book*.svg` of [Bootstrap Icons](https://icons.getbootstrap.com), and `index.json` lists their file
names. They are not in the sources: the build downloads them, checks their SHA-256 and embeds them in the jar (see
`jeka-src/Custom.java`). The first build thus needs access to GitHub; the next ones use the copy in `.jeka-work`.

More build commands and the project conventions are in [AGENTS.md](AGENTS.md).
