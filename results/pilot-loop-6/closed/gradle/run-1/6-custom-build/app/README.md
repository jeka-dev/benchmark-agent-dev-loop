# Library API

Spring Boot REST API managing books and loans, backed by an in-memory H2 database (data is lost on shutdown).
Requires Java 21.

```sh
./gradlew build                        # compile, test, package
java -jar build/libs/library-1.0.0.jar # serve on http://localhost:8080
```

| Method and path          | Body                                | Success | Errors             |
|--------------------------|-------------------------------------|---------|--------------------|
| `POST /books`            | `{"title": "...", "author": "..."}` | 201     | 400, 422           |
| `GET /books`             |                                     | 200     |                    |
| `GET /books/{id}`        |                                     | 200     | 404                |
| `GET /books/export`      |                                     | 200     |                    |
| `POST /books/import`     | CSV (`text/csv`)                    | 201     | 400, 422           |
| `POST /books/{id}/loans` | `{"borrower": "..."}`               | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`|                                     | 200     | 404, 409           |

A missing or blank value gets 422; a body that cannot be parsed gets 400. Errors are returned as JSON problem details
(RFC 9457).

A borrower can have at most 3 books on loan at the same time; a further loan gets 409. Borrower names are compared
ignoring case.

## CSV

The export has the columns `id,title,author,available`. The import expects a first line `title,author`, in UTF-8
unless the `Content-Type` states another charset, and creates either all the books or, if any line is invalid, none:

```sh
curl http://localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv http://localhost:8080/books/import
```

## Icons

The `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com) are served under `/icons/`, for example
`/icons/book.svg`, and `/icons/index.json` lists their names. They are not in the sources: the `fetchIcons` Gradle task
downloads them, checks the SHA-256 of the archive and embeds them in the jar. It runs as part of the build, which
therefore needs access to github.com the first time and after a `clean`.
