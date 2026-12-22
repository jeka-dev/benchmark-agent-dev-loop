# Library API

REST API managing books and loans. Spring Boot 4, JPA, in-memory H2, Java 21. Data is lost when the application stops.

Built with [JeKa](https://jeka.dev). `./jeka` downloads the right JeKa and JDK versions if needed.

```shell
./jeka project: test pack     # run the tests, then create the runnable jar
java -jar jeka-output/com.example.library.jar     # start on port 8080 (or: ./jeka -p)
```

| Request                    | Body              | Success | Errors        |
|----------------------------|-------------------|---------|---------------|
| `POST /books`              | `title`, `author` | 201     | 400           |
| `GET /books`               |                   | 200     |               |
| `GET /books/{id}`          |                   | 200     | 404           |
| `POST /books/{id}/loans`   | `borrower`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                   | 200     | 404, 409      |

Build conventions are in [AGENTS.md](AGENTS.md).
