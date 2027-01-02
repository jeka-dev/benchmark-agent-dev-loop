# Library API

Spring Boot REST API for books and loans, using JPA on in-memory H2. Requires Java 21.

    ./gradlew build                      # compile, test, package
    java -jar build/libs/library-1.0.0.jar   # listens on port 8080

Data is lost when the application stops.

| Method | Path                  | Success | Errors        |
|--------|-----------------------|---------|---------------|
| POST   | `/books`              | 201     | 400           |
| GET    | `/books`              | 200     |               |
| GET    | `/books/{id}`         | 200     | 404           |
| POST   | `/books/{id}/loans`   | 201     | 400, 404, 409 |
| POST   | `/loans/{id}/return`  | 200     | 404, 409      |
