# Library API

Java 21, Spring Boot, JPA, in-memory H2. Data is lost when the application stops.

    mvn package                          # build and test
    java -jar target/library-1.0.0.jar   # listens on :8080

| Method | Path                 | Body                  | Success | Errors   |
|--------|----------------------|-----------------------|---------|----------|
| POST   | /books               | `{"title","author"}`  | 201     | 400      |
| GET    | /books               |                       | 200     |          |
| GET    | /books/{id}          |                       | 200     | 404      |
| POST   | /books/{id}/loans    | `{"borrower"}`        | 201     | 400, 404, 409 |
| POST   | /loans/{id}/return   |                       | 200     | 404, 409 |

Title, author and borrower are limited to 255 characters (400 if longer).
