# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

    ./gradlew build                     # compile, test, package
    java -jar build/libs/library.jar    # listens on port 8080

| Method | Path                | Body                  | Success | Errors        |
|--------|---------------------|-----------------------|---------|---------------|
| POST   | /books              | `{"title","author"}`  | 201     | 400           |
| GET    | /books              |                       | 200     |               |
| GET    | /books/{id}         |                       | 200     | 404           |
| POST   | /books/{id}/loans   | `{"borrower"}`        | 201     | 400, 404, 409 |
| POST   | /loans/{id}/return  |                       | 200     | 404, 409      |

Title, author and borrower are limited to 255 characters (400 if longer).
