# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

    ./gradlew build                      # compile, test, package
    java -jar build/libs/library-1.0.0.jar

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| POST | /books | `{"title","author"}` | 201 | 400 |
| GET | /books | | 200 | |
| GET | /books/{id} | | 200 | 404 |
| POST | /books/{id}/loans | `{"borrower"}` | 201 | 400, 404, 409 |
| POST | /loans/{id}/return | | 200 | 404, 409 |
| GET | /books/export | | 200 `text/csv` (`id,title,author,available`) | |
| POST | /books/import | `text/csv`, UTF-8, first line `title,author` | 201 `{"imported": n}` | 400 |

Title, author and borrower are limited to 255 characters (400 if longer).

Import is all or nothing. Empty lines are skipped.
