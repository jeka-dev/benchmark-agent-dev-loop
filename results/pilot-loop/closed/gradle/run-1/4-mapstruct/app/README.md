# Library API

Spring Boot REST API to manage books and loans. Data lives in an in-memory H2 database and is lost on shutdown.

Requires Java 21.

```sh
./gradlew build                        # compile, test, package
java -jar build/libs/library-1.0.0.jar # listens on port 8080
```

| Method | Path                | Body                | Success | Errors        |
|--------|---------------------|---------------------|---------|---------------|
| POST   | `/books`            | `{title, author}`   | 201     | 400, 422      |
| GET    | `/books`            |                     | 200     |               |
| GET    | `/books/{id}`       |                     | 200     | 404           |
| GET    | `/books/export`     |                     | 200     |               |
| POST   | `/books/import`     | CSV: `title,author` | 201     | 400, 422      |
| POST   | `/books/{id}/loans` | `{borrower}`        | 201     | 400, 404, 409, 422 |
| POST   | `/loans/{id}/return`|                     | 200     | 404, 409      |

A missing or blank value gives a 422; any other invalid input a 400, including text over 255 characters.
A borrower (ignoring case) can have at most 3 books on loan; a further loan gives a 409.
Errors use the `application/problem+json` format.

Export and import use UTF-8 `text/csv`. An import is all or nothing: one invalid line rejects the whole file.

```sh
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```
