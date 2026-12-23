# Library API

REST API to manage books and loans. Java 21, Spring Boot, JPA on in-memory H2, MapStruct, built with
[JeKa](https://jeka.dev).

```shell
./jeka project: test pack --clean          # run the tests, then create the jar
java -jar jeka-output/com.example.library.jar         # listens on port 8080 (needs Java 21+)
./jeka -p                                  # or run the jar with the JDK managed by JeKa
```

| Request                    | Body                                 | Success | Errors        |
|----------------------------|--------------------------------------|---------|---------------|
| `POST /books`              | `{"title": "...", "author": "..."}`  | 201     | 400, 422      |
| `GET /books`               |                                      | 200     |               |
| `GET /books/{id}`          |                                      | 200     | 404           |
| `GET /books/export`        |                                      | 200     |               |
| `POST /books/import`       | CSV, see below                       | 201     | 400, 422      |
| `POST /books/{id}/loans`   | `{"borrower": "..."}`                | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                                      | 200     | 404, 409      |
| `GET /icons/index.json`    |                                      | 200     |               |
| `GET /icons/{name}.svg`    |                                      | 200     | 404           |

CSV is `text/csv` in UTF-8. The export has the columns `id,title,author,available`. The import expects the columns
`title,author`, and imports nothing if any line is invalid, blank lines included:

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

A missing or blank value gets a 422, CSV import included. Any other invalid request gets a 400.

A borrower can have at most 3 books on loan at the same time, a further loan gets a 409. Borrower names are compared
ignoring case.

The icons are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3. `jeka-src/IconsKBean.java`
embeds them at build time: the archive is downloaded once, checked, and kept in `.jeka-work`. So the first build needs
access to GitHub.

Text fields are limited to 255 characters. Data is lost when the application stops.
