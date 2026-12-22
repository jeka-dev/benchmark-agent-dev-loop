# Library API

Spring Boot REST API to manage books and loans, stored in an in-memory H2 database
(data is lost when the application stops). Requires Java 21 and Maven.

```sh
mvn clean package                    # build and run the tests
java -jar target/library-1.0.0.jar   # listen on http://localhost:8080
```

| Request                                             | Success | Errors        |
|-----------------------------------------------------|---------|---------------|
| `POST /books` `{"title": "...", "author": "..."}`   | 201     | 400, 422      |
| `GET /books`                                        | 200     |               |
| `GET /books/{id}`                                   | 200     | 404           |
| `GET /books/export` (CSV)                           | 200     |               |
| `POST /books/import` (CSV body)                     | 201     | 400, 422      |
| `POST /books/{id}/loans` `{"borrower": "..."}`      | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`                           | 200     | 404, 409      |
| `GET /icons/index.json`                             | 200     |               |
| `GET /icons/{name}`, e.g. `/icons/book.svg`         | 200     | 404           |

The export has the columns `id,title,author,available`. The import takes a `text/csv` body whose
first line is `title,author`; it is all or nothing, and empty lines are ignored:

```sh
curl http://localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv http://localhost:8080/books/import
```

A missing or blank value is a 422. Text fields are limited to 255 characters (400 beyond that).
A borrower can have at most 3 books on loan at the same time (409 beyond that), names being compared
ignoring case.
Errors are returned as `application/problem+json` (RFC 9457).

## Icons

The build downloads [Bootstrap Icons](https://github.com/twbs/icons), checks the SHA-256 of the archive
and embeds its `book*.svg` icons, with an `index.json` listing them, in the jar (see `src/build/icons.xml`).
The archive is kept in `target/icons`, so building after `mvn clean` needs access to github.com.
