# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2).

```
./gradlew build                    # compile, test, package
java -jar build/libs/library.jar   # listens on port 8080
```

| Method | Path | Success | Errors |
|---|---|---|---|
| POST | `/books` | 201 | 400 |
| GET | `/books` | 200 | |
| GET | `/books/{id}` | 200 | 404 |
| GET | `/books/export` (`text/csv`) | 200 | |
| POST | `/books/import` (`text/csv`, header `title,author`) | 201 | 400, 415 |
| POST | `/books/{id}/loans` | 201 | 400, 404, 409 |
| POST | `/loans/{id}/return` | 200 | 404, 409 |

An import is all or nothing: one invalid line rejects the whole file. Empty lines are ignored.

Text fields are limited to 255 characters (400 beyond that). Data is lost on shutdown.
