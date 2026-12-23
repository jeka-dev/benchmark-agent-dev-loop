# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                          # compile, test, package
java -jar build/libs/library-1.0.0.jar   # listens on port 8080
```

| Method and path           | Body              | Success | Errors        |
|---------------------------|-------------------|---------|---------------|
| `POST /books`             | `title`, `author` | 201     | 400, 422      |
| `GET /books`              |                   | 200     |               |
| `GET /books/{id}`         |                   | 200     | 404           |
| `GET /books/export`       |                   | 200     |               |
| `POST /books/import`      | CSV, see below    | 201     | 400, 415, 422 |
| `POST /books/{id}/loans`  | `borrower`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                   | 200     | 404, 409      |

The export is UTF-8 CSV with the columns `id,title,author,available`. The import takes UTF-8 CSV
(`Content-Type: text/csv`) whose first line is `title,author`; if any line is invalid, nothing is imported:

```sh
curl -H 'Content-Type: text/csv' --data-binary @books.csv http://localhost:8080/books/import
```

A missing or blank value gives a 422, any other invalid content a 400. A borrower (name compared ignoring case)
can have at most 3 books on loan at the same time; a further loan gives a 409.

Text fields are limited to 1000 characters. Data is lost when the application stops.
