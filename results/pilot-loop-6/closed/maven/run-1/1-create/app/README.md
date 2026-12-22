# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2: data is lost on shutdown).

```sh
mvn clean package                  # build and run the tests
java -jar target/library-1.0.0.jar # listens on http://localhost:8080
```

| Request                                         | Success | Errors        |
|-------------------------------------------------|---------|---------------|
| `POST /books` `{"title", "author"}`             | 201     | 400           |
| `GET /books`                                    | 200     |               |
| `GET /books/{id}`                               | 200     | 404           |
| `POST /books/{id}/loans` `{"borrower"}`         | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`                       | 200     | 404, 409      |
