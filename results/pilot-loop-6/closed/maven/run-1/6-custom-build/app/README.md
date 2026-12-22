# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2: data is lost on shutdown).

```sh
mvn clean package                  # build and run the tests
java -jar target/library-1.0.0.jar # listens on http://localhost:8080
```

| Request                                         | Success | Errors        |
|-------------------------------------------------|---------|---------------|
| `POST /books` `{"title", "author"}`             | 201     | 422           |
| `GET /books`                                    | 200     |               |
| `GET /books/{id}`                               | 200     | 404           |
| `GET /books/export` (CSV)                       | 200     |               |
| `POST /books/import` (`text/csv`)               | 201     | 400, 422      |
| `POST /books/{id}/loans` `{"borrower"}`         | 201     | 404, 409, 422 |
| `POST /loans/{id}/return`                       | 200     | 404, 409      |

CSV import expects a first line `title,author`; it is all or nothing:

```sh
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

A missing or blank value gets 422; a request that cannot be read (malformed JSON or CSV) gets 400.
A borrower can have at most 3 books on loan at the same time (409 beyond); names are compared ignoring case.

## Icons

The build downloads [Bootstrap Icons](https://github.com/twbs/icons), checks the SHA-256 of the archive, and embeds
the `book*.svg` icons in the jar with an `index.json` listing them (see `src/build/icons.xml`). They are served at
`GET /icons/<name>.svg` and `GET /icons/index.json`. The first build, and any build after `mvn clean`, needs access
to GitHub. To change version, update `icons.url` and `icons.sha256` in `pom.xml`.
