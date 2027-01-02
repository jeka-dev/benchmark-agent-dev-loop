# Library API

Spring Boot REST API managing books and loans (Java 21, JPA, in-memory H2), built with [JeKa](https://jeka.dev).

```shell
jeka project: build --clean                   # run the tests and create the jar
java -jar jeka-output/com.example.library.jar # listens on port 8080
```

| Request                   | Body                  | Success | Errors        |
|---------------------------|-----------------------|---------|---------------|
| `POST /books`             | `{"title", "author"}` | 201     | 400           |
| `GET /books`              |                       | 200     |               |
| `GET /books/{id}`         |                       | 200     | 404           |
| `GET /books/export`       |                       | 200     |               |
| `POST /books/import`      | CSV, `title,author`   | 201     | 400, 415      |
| `POST /books/{id}/loans`  | `{"borrower"}`        | 201     | 400, 404, 409 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409      |

Text fields are limited to 255 characters (400 beyond). Data is lost when the application stops.
