# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

    ./gradlew build                     # compile, test, package
    java -jar build/libs/library.jar    # listens on port 8080

| Method | Path                | Body                  | Success | Errors        |
|--------|---------------------|-----------------------|---------|---------------|
| POST   | /books              | `{"title","author"}`  | 201     | 400, 422      |
| GET    | /books              |                       | 200     |               |
| GET    | /books/{id}         |                       | 200     | 404           |
| POST   | /books/{id}/loans   | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| POST   | /loans/{id}/return  |                       | 200     | 404, 409      |
| GET    | /books/export       |                       | 200     |               |
| POST   | /books/import       | `text/csv`            | 201     | 400, 422      |

A missing or blank value gets 422. Malformed input gets 400, as do titles, authors and borrowers
longer than 255 characters.

A borrower can have at most 3 books on loan (409 beyond that). Names are compared ignoring case.

## CSV

Files are UTF-8. Export columns are `id,title,author,available`. An import starts with `title,author`
and is all or nothing: a blank or missing value or an empty line (422), or an extra column (400), rejects the
whole file.

    curl localhost:8080/books/export -o books.csv
    curl -H 'Content-Type: text/csv' --data-binary @new-books.csv localhost:8080/books/import

## Icons

The build downloads Bootstrap Icons 1.11.3 (MIT licence), verifies its SHA-256, and packs the `book*.svg`
icons into the jar (task `fetchIcons`). They are served at `/icons/<name>.svg`, listed by `/icons/index.json`.
The first build, and the first one after `clean`, needs access to github.com.

## Genres

`GET /genres` lists the genres of `catalog/genres.json`. The build validates that file against
`catalog/genres.schema.json` (and checks that codes are unique), then generates the `Genre` enum in
`build/generated/sources/genres`. To add a genre, edit the JSON file and rebuild. A new *property*
also needs support in `buildSrc/src/main/java/GenerateGenres.java`; the build fails until then.
