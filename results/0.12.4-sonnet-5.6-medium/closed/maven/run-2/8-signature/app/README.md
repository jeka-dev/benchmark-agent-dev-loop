# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

```sh
mvn package                     # build and run the tests
java -jar target/library.jar    # listens on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv` | 201 | 400, 415, 422 |
| `GET /icons/{name}.svg` | | 200, `image/svg+xml` | 404 |
| `GET /icons/index.json` | | 200 | |
| `GET /genres` | | 200 | |

A missing or blank `title`, `author` or `borrower` gets 422. Values over 255 characters and
malformed requests get 400.

A borrower can have at most 3 books on loan at a time (409 beyond that). Names are compared
ignoring case.

An import file starts with the line `title,author` and is read as UTF-8 unless the
`Content-Type` names another charset. It is all or nothing: any invalid line, including
an empty one, rejects the whole file.

```sh
curl -o books.csv localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @new-books.csv localhost:8080/books/import
```

## Icons

The build downloads Bootstrap Icons 1.11.3 from GitHub, checks its SHA-256 and packages the
`book*.svg` icons with an `index.json` listing them (`build-tools/FetchIcons.java`). A build
therefore needs access to github.com, except when `target/` still holds the archive.

## Genres

Genres are listed in `catalog/genres.json`. The build validates that file against
`catalog/genres.schema.json`, also requires each `code` to be unique, and generates the
`Genre` enum from it (`build-tools/GenerateGenres.java`). To add a genre, edit the JSON
file and rebuild.

## Signed list of libraries

After creating the jar, the build writes `target/libraries.json` (the SHA-256 of each embedded
library) and its detached signature `target/libraries.json.p7s` (`build-tools/SignLibraries.java`).
The key is `signing/key.pem`; set `SIGNING_PASSWORD` to its password, `library-demo` being the default.
Deliver the three files together. To check the signature:

```sh
openssl cms -verify -binary -inform DER -in target/libraries.json.p7s \
    -content target/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```
