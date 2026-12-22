# Library API

Spring Boot REST API managing the books and loans of a library. Data is kept in an in-memory H2 database, so the
library is empty at each startup.

| Request                                                    | Success | Errors        |
|------------------------------------------------------------|---------|---------------|
| `POST /books` `{"title": "...", "author": "..."}`          | 201     | 400           |
| `GET /books`                                               | 200     |               |
| `GET /books/{id}`                                          | 200     | 404           |
| `POST /books/{id}/loans` `{"borrower": "..."}`             | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`                                  | 200     | 404, 409      |

## Build and run

Built with [JeKa](https://jeka.dev) on Java 21. `./jeka` downloads JeKa and the JDK if needed.

```shell
./jeka project: build     # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar   # listen on port 8080
```

More build commands and the project conventions are in [AGENTS.md](AGENTS.md).
