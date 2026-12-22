# Library API

Spring Boot REST API managing the books and loans of a library. Data is kept in an in-memory H2 database, so the
library is empty at each startup.

| Request                                                    | Success | Errors        |
|------------------------------------------------------------|---------|---------------|
| `POST /books` `{"title": "...", "author": "..."}`          | 201     | 400, 422      |
| `GET /books`                                               | 200     |               |
| `GET /books/{id}`                                          | 200     | 404           |
| `GET /books/export`                                        | 200     |               |
| `POST /books/import` (CSV)                                 | 201     | 400, 415, 422 |
| `POST /books/{id}/loans` `{"borrower": "..."}`             | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`                                  | 200     | 404, 409      |

- A missing or blank value gets 422, in JSON and in CSV. Other invalid requests, such as malformed JSON, get 400.
- A borrower can have at most 3 books on loan at the same time: a further loan gets 409. Names are compared ignoring case.

## CSV

`GET /books/export` returns `text/csv` in UTF-8, with the columns `id,title,author,available`. `POST /books/import`
takes a `text/csv` body whose first line is `title,author`, and imports all its books, or none if any line is invalid.

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

## Build and run

Built with [JeKa](https://jeka.dev) on Java 21. `./jeka` downloads JeKa and the JDK if needed.

```shell
./jeka project: build     # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar   # listen on port 8080
```

More build commands and the project conventions are in [AGENTS.md](AGENTS.md).
