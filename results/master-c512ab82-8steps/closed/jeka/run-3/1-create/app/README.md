# Library API

Spring Boot REST API to manage books and loans, stored with JPA in an in-memory H2 database.

Built with [JeKa](https://jeka.dev), on Java 21. The `./jeka` wrapper downloads JeKa and the JDK if needed.

```shell
./jeka project: build --clean          # run the tests and create the jar
java -jar jeka-output/com.example.library.jar   # run it on port 8080 (or: ./jeka project: runJar)
```

| Request                    | Body                 | Success | Errors        |
|----------------------------|----------------------|---------|---------------|
| `POST /books`              | `{"title","author"}` | 201     | 400           |
| `GET /books`               |                      | 200     |               |
| `GET /books/{id}`          |                      | 200     | 404           |
| `POST /books/{id}/loans`   | `{"borrower"}`       | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                      | 200     | 404, 409      |

Titles, authors and borrowers are limited to 255 characters (400 beyond).
