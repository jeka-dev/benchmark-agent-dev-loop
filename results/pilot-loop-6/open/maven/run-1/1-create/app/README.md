# Library API

Spring Boot REST API to manage books and loans, stored in an in-memory H2 database
(data is lost when the application stops). Requires Java 21 and Maven.

```sh
mvn clean package                    # build and run the tests
java -jar target/library-1.0.0.jar   # listen on http://localhost:8080
```

| Request                                             | Success | Errors        |
|-----------------------------------------------------|---------|---------------|
| `POST /books` `{"title": "...", "author": "..."}`   | 201     | 400           |
| `GET /books`                                        | 200     |               |
| `GET /books/{id}`                                   | 200     | 404           |
| `POST /books/{id}/loans` `{"borrower": "..."}`      | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`                           | 200     | 404, 409      |

Text fields are limited to 255 characters (400 beyond that).
Errors are returned as `application/problem+json` (RFC 9457).
