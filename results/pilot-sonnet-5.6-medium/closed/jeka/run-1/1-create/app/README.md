# Library API

Spring Boot REST API to manage books and loans, with JPA on an in-memory H2 database (data is lost on restart).
Requires Java 21, which JeKa downloads if needed.

```shell
./jeka project: build                    # run the tests and create the jar
java -jar jeka-output/org.acme.library.jar   # listens on port 8080
```

| Request                   | Body                  | Success | Errors        |
|---------------------------|-----------------------|---------|---------------|
| `POST /books`             | `{"title", "author"}` | 201     | 400           |
| `GET /books`              |                       | 200     |               |
| `GET /books/{id}`         |                       | 200     | 404           |
| `POST /books/{id}/loans`  | `{"borrower"}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409      |

Titles, authors and borrower names are limited to 255 characters (400 beyond).
Build commands and project conventions are in [AGENTS.md](AGENTS.md).
