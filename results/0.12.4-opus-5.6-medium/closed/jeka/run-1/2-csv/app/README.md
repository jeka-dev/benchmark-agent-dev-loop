# Library API

Spring Boot REST API managing books and loans (Java 21, JPA, in-memory H2: data is lost on shutdown).

```shell
./jeka project: build --clean                   # run the tests and create the jar
java -jar jeka-output/org.example.library.jar   # start on port 8080 (Java 21)
```

| Request                   | Body                 | Success | Errors        |
|---------------------------|----------------------|---------|---------------|
| `POST /books`             | `{"title","author"}` | 201     | 400           |
| `GET /books`              |                      | 200     |               |
| `GET /books/export`       |                      | 200     |               |
| `POST /books/import`      | CSV `title,author`   | 201     | 400           |
| `GET /books/{id}`         |                      | 200     | 404           |
| `POST /books/{id}/loans`  | `{"borrower"}`       | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                      | 200     | 404, 409      |

Texts are limited to 255 characters (400 beyond).

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
