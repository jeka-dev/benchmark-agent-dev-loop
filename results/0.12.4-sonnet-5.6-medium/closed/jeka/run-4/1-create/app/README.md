# library

REST API to manage books and loans (Java 21, Spring Boot, JPA, in-memory H2). Data is lost on restart.

```shell
jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar   # listen on port 8080 (needs Java 21)
jeka project: runJar                         # same, with the JDK managed by JeKa
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400 |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409 |
| `POST /loans/{id}/return` | 200 | 404, 409 |

`title`, `author` and `borrower` are limited to 255 characters (400 beyond).

Built with [JeKa](https://jeka.dev); see [AGENTS.md](AGENTS.md).
