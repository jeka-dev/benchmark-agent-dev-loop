# Library API

Spring Boot REST API for books and loans, using JPA on in-memory H2. Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (CSV: `id,title,author,available`) | 200 | |
| `POST /books/import` (`text/csv`, first line `title,author`) | 201 | 400, 422; nothing imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower limit reached, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |

A missing or blank value gets 422; other invalid input gets 400. A borrower can have at most 3 books
on loan at a time (names are compared ignoring case).

Text fields are limited to 1000 characters (400 beyond that). Data is lost on shutdown.
