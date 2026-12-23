# Library API

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

REST API managing books and loans: Spring Boot, JPA, in-memory H2 (data is lost on stop). Requires no preinstalled
JDK: JeKa downloads Java 21.

```shell
./jeka project: build --clean        # run the tests, create jeka-output/library.jar
java -jar jeka-output/library.jar    # listen on port 8080
```

| Request                    | Body                | Success | Errors             |
|----------------------------|---------------------|---------|--------------------|
| `POST /books`              | `title`, `author`   | 201     | 400, 422           |
| `GET /books`               |                     | 200     |                    |
| `GET /books/{id}`          |                     | 200     | 404                |
| `GET /books/export`        |                     | 200     |                    |
| `POST /books/import`       | CSV                 | 201     | 400, 422           |
| `POST /books/{id}/loans`   | `borrower`          | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                     | 200     | 404, 409           |
| `GET /icons/{name}`        |                     | 200     | 404                |

The export is a UTF-8 `text/csv` file: `id,title,author,available`. The import takes a `text/csv` body starting with the
line `title,author`, in UTF-8 unless the `Content-Type` says otherwise, and creates all the books or none.

A missing or blank value is refused with 422, other invalid content with 400. Text fields are limited to 255 characters.

A borrower can have 3 books on loan at the same time, a further loan gets 409. Borrower names are compared ignoring case.

The build downloads [Bootstrap Icons](https://icons.getbootstrap.com), checks the archive, and embeds the `book*.svg` icons in the
jar with `index.json`, the list of their names: see `jeka-src/Custom.java`. The archive is kept in `.jeka-work`.
