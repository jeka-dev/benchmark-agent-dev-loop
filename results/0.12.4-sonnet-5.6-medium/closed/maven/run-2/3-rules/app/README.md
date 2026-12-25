# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

```sh
mvn package                     # build and run the tests
java -jar target/library.jar    # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv` | 201 | 400, 415, 422 |

A missing or blank `title`, `author` or `borrower` gets 422. Values over 255 characters and
malformed requests get 400.

A borrower can have at most 3 books on loan at a time (409 beyond that). Names are compared
ignoring case.

An import file starts with the line `title,author` and is read as UTF-8 unless the
`Content-Type` names another charset. It is all or nothing: any invalid line, including
an empty one, rejects the whole file.

```sh
curl -o books.csv localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @new-books.csv localhost:8080/books/import
```
