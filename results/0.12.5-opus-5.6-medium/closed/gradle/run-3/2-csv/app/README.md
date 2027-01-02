# Library API

Spring Boot REST API for books and loans, using JPA on in-memory H2. Requires Java 21.

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (CSV: `id,title,author,available`) | 200 | |
| `POST /books/import` (`text/csv`, first line `title,author`) | 201 | 400, nothing imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |

Text fields are limited to 1000 characters (400 beyond that). Data is lost on shutdown.
