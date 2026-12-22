# Library

REST API to manage books and loans: Spring Boot, JPA, in-memory H2 (data is lost on shutdown), Java 21.

Built with [JeKa](https://jeka.dev), which downloads the JDK if needed. `./jeka` works without installing anything.

```shell
./jeka project: build                         # run the tests and create the jar
java -jar jeka-output/com.example.library.jar # run on port 8080, needs Java 21+
./jeka project: runJar                        # same, with the JDK of the build
```

| Request                                        | Success | Errors        |
|------------------------------------------------|---------|---------------|
| `POST /books` `{"title", "author"}`            | 201     | 400           |
| `GET /books`                                   | 200     |               |
| `GET /books/{id}`                              | 200     | 404           |
| `POST /books/{id}/loans` `{"borrower"}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`                      | 200     | 404, 409      |

Text fields are limited to 255 characters (400 beyond). More build commands are in [AGENTS.md](AGENTS.md).
