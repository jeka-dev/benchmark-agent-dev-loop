# Library

REST API to manage books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database.

Built with [JeKa](https://jeka.dev). More build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar  # run on port 8080 (or: ./jeka project: runJar)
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
| `GET /genres`              |                     | 200     |                    |
| `GET /icons/index.json`    |                     | 200     |                    |
| `GET /icons/{name}`        |                     | 200     | 404                |

A missing or blank value gives 422, other invalid requests 400. A borrower can have 3 books on loan at the same time, a
further loan gives 409. Borrower names are compared ignoring case.

The export is a UTF-8 CSV file with the columns `id,title,author,available`. The import takes a UTF-8 `text/csv` body
whose first line is `title,author`, and creates all the books or none:

```shell
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

The icons are not in the sources: the build downloads [Bootstrap Icons](https://github.com/twbs/icons), checks its SHA-256, and
embeds the `book*.svg` files in the jar with an `index.json` of their names. See `jeka-src/IconsKBean.java`.

The genres are in `catalog/genres.json`: add one there and build again. The build validates this file against
`catalog/genres.schema.json`, and generates the `Genre` enum from it. See `jeka-src/GenresKBean.java`.

The build also writes, next to the jar, `libraries.json`: the libraries embedded in the jar with their SHA-256. It signs this
file with the key of `signing/`, whose password is given by the `SIGNING_PASSWORD` environment variable. See
`jeka-src/LibrariesKBean.java`. To check the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Text fields are limited to 255 characters. Data is lost when the application stops.
