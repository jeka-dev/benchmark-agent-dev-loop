# Library API

REST API to manage books and loans. Spring Boot 4, JPA, in-memory H2, Java 21, built with [JeKa](https://jeka.dev).

`jeka` can be replaced by `./jeka` (Linux/macOS) or `.\jeka.ps1` (Windows): these scripts download the right
JeKa and JDK versions if needed.

```shell
jeka project: build      # clean, compile, test, and create the jar in jeka-output/
jeka project: test       # run the tests only
jeka project: runJar     # run the jar, on port 8080
```

| Request                    | Body                | Success | Errors                                               |
|----------------------------|---------------------|---------|------------------------------------------------------|
| `POST /books`              | `{"title","author"}`| 201     | 422 missing value                                    |
| `GET /books`               |                     | 200     |                                                      |
| `GET /books/{id}`          |                     | 200     | 404 unknown book                                     |
| `GET /books/export`        |                     | 200     |                                                      |
| `POST /books/import`       | CSV `title,author`  | 201     | 400 invalid CSV, 422 missing value                   |
| `POST /books/{id}/loans`   | `{"borrower"}`      | 201     | 404 unknown book, 409 on loan or limit, 422 missing value |
| `POST /loans/{id}/return`  |                     | 200     | 404 unknown loan, 409 already returned               |

The export and the import are `text/csv` in UTF-8. The import must start with the line `title,author`.
If any line is invalid, nothing is imported.

A value is missing when it is absent or blank. Malformed requests, and text over 255 characters, give 400.

A borrower can have at most 3 books on loan at the same time. Names are compared ignoring case.

Data is lost when the application stops.
