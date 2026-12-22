# Library API

Spring Boot REST API managing books and loans, backed by an in-memory H2 database (data is lost on shutdown).
Requires Java 21.

```sh
./gradlew build                        # compile, test, package
java -jar build/libs/library-1.0.0.jar # serve on http://localhost:8080
```

| Method and path          | Body                                | Success | Errors        |
|--------------------------|-------------------------------------|---------|---------------|
| `POST /books`            | `{"title": "...", "author": "..."}` | 201     | 400           |
| `GET /books`             |                                     | 200     |               |
| `GET /books/{id}`        |                                     | 200     | 404           |
| `GET /books/export`      |                                     | 200     |               |
| `POST /books/import`     | CSV (`text/csv`)                    | 201     | 400           |
| `POST /books/{id}/loans` | `{"borrower": "..."}`               | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`|                                     | 200     | 404, 409      |

Errors are returned as JSON problem details (RFC 9457).

## CSV

The export has the columns `id,title,author,available`. The import expects a first line `title,author`, in UTF-8
unless the `Content-Type` states another charset, and creates either all the books or, if any line is invalid, none:

```sh
curl http://localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv http://localhost:8080/books/import
```
