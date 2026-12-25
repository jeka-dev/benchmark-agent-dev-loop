# Library API

Spring Boot REST API managing books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Method and path          | Body                | Success | Errors        |
|--------------------------|---------------------|---------|---------------|
| `POST /books`            | `title`, `author`   | 201     | 400           |
| `GET /books`             |                     | 200     |               |
| `GET /books/{id}`        |                     | 200     | 404           |
| `GET /books/export`      |                     | 200     |               |
| `POST /books/import`     | CSV: `title,author` | 201     | 400, 415      |
| `POST /books/{id}/loans` | `borrower`          | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`|                     | 200     | 404, 409      |

CSV is exchanged as `text/csv` in UTF-8. The import is all or nothing:

```sh
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

Text fields are limited to 255 characters. Data is lost when the application stops.
