# Library API

REST API to manage books and loans. Java 21, Spring Boot, JPA, in-memory H2 (data is lost on shutdown).

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201 | 400, 422 |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |

A missing or blank value gives 422; other invalid requests give 400.
A borrower can have at most 3 books on loan at once (409 beyond that); names are compared ignoring case.
Text fields are limited to 255 characters (400 beyond that).
An import is all or nothing: one invalid line rejects the whole file. Empty lines are ignored.
Errors use the `application/problem+json` format.
