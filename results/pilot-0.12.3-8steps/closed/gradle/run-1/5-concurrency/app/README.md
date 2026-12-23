# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on restart).
Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # serve on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv` | 201 | 400, 422 (nothing is imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 (already on loan, or borrower at the limit), 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 (already returned) |

The export starts with the line `id,title,author,available`; an import must start with `title,author`.
Both use standard CSV quoting (RFC 4180). An import is read as UTF-8 unless its `Content-Type` declares
another charset, and its empty lines are ignored.

```sh
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

A borrower can have at most 3 books on loan at the same time; names are compared ignoring case.

A missing or blank value is refused with 422. Other invalid input (malformed JSON or CSV, text over
1000 characters) is refused with 400. Errors are returned as `application/problem+json`.
