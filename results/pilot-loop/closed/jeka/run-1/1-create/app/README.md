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
| `POST /books`              | `{"title","author"}`| 201     | 400 invalid body                                     |
| `GET /books`               |                     | 200     |                                                      |
| `GET /books/{id}`          |                     | 200     | 404 unknown book                                     |
| `POST /books/{id}/loans`   | `{"borrower"}`      | 201     | 400 invalid body, 404 unknown book, 409 on loan      |
| `POST /loans/{id}/return`  |                     | 200     | 404 unknown loan, 409 already returned               |

Text values are limited to 255 characters. Data is lost when the application stops.
