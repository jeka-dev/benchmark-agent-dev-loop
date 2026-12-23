# Library API

REST API to manage books and loans. Java 21, Spring Boot, JPA on in-memory H2, built with [JeKa](https://jeka.dev).

```shell
./jeka project: test pack --clean          # run the tests, then create the jar
java -jar jeka-output/com.example.library.jar         # listens on port 8080 (needs Java 21+)
./jeka -p                                  # or run the jar with the JDK managed by JeKa
```

| Request                    | Body                                 | Success | Errors        |
|----------------------------|--------------------------------------|---------|---------------|
| `POST /books`              | `{"title": "...", "author": "..."}`  | 201     | 400           |
| `GET /books`               |                                      | 200     |               |
| `GET /books/{id}`          |                                      | 200     | 404           |
| `GET /books/export`        |                                      | 200     |               |
| `POST /books/import`       | CSV, see below                       | 201     | 400           |
| `POST /books/{id}/loans`   | `{"borrower": "..."}`                | 201     | 400, 404, 409 |
| `POST /loans/{id}/return`  |                                      | 200     | 404, 409      |

CSV is `text/csv` in UTF-8. The export has the columns `id,title,author,available`. The import expects the columns
`title,author`, and imports nothing if any line is invalid, blank lines included:

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

Text fields are limited to 255 characters. Data is lost when the application stops.
