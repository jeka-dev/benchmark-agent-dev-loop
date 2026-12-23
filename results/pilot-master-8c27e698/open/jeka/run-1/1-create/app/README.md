# Library API

REST API managing books and loans. Spring Boot, JPA and an in-memory H2 database, on Java 21.

```shell
./jeka project: build --clean        # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar    # listens on port 8080
```

`./jeka project: runJar` runs the jar with the JDK managed by JeKa, if Java 21 is not installed.

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `title`, `author` | 201 | 400 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `borrower` | 201 | 400, 404, 409 already on loan |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |

Texts are limited to 255 characters (400 beyond). Data is lost when the application stops.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
