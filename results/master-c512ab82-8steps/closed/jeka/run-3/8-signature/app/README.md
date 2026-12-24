# Library API

Spring Boot REST API to manage books and loans, stored with JPA in an in-memory H2 database.

Built with [JeKa](https://jeka.dev), on Java 21. The `./jeka` wrapper downloads JeKa and the JDK if needed.

```shell
./jeka project: build --clean          # run the tests and create the jar
java -jar jeka-output/com.example.library.jar   # run it on port 8080 (or: ./jeka project: runJar)
```

| Request                    | Body                 | Success | Errors             |
|----------------------------|----------------------|---------|--------------------|
| `POST /books`              | `{"title","author"}` | 201     | 400, 422           |
| `GET /books`               |                      | 200     |                    |
| `GET /books/{id}`          |                      | 200     | 404                |
| `POST /books/{id}/loans`   | `{"borrower"}`       | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                      | 200     | 404, 409           |
| `GET /books/export`        |                      | 200     |                    |
| `POST /books/import`       | CSV `title,author`   | 201     | 400, 415, 422      |
| `GET /genres`              |                      | 200     |                    |
| `GET /icons/{name}.svg`    |                      | 200     | 404                |
| `GET /icons/index.json`    |                      | 200     |                    |

A missing or blank value is refused with 422, other invalid content with 400. Titles, authors and borrowers are limited
to 255 characters (400 beyond).

A borrower can have at most 3 books on loan at the same time (409 beyond). Names are compared ignoring case.

CSV import and export use the `text/csv` content type, in UTF-8. The export starts with the line
`id,title,author,available`, the import must start with the line `title,author`. An import with an invalid line creates
no book; empty lines are ignored.

The API returns DTOs (`BookResponse`, `LoanResponse`), mapped from the JPA entities by `BookMapper` and `LoanMapper`.
[MapStruct](https://mapstruct.org) generates their implementations during the build, in
`jeka-output/generated-sources`.

The icons are not in the sources: `jeka-src/Icons.java` plugs a task in the build, which downloads
[Bootstrap Icons](https://icons.getbootstrap.com), checks the SHA-256 of the archive, and embeds the icons named `book*.svg`
with their index. The archive is kept in `.jeka-work`, so only the first build needs the network for it.

The genres are described in `catalog/genres.json`. On each build, `jeka-src/Genres.java` validates this file against
`catalog/genres.schema.json`, and generates the `Genre` enum from it in `jeka-output/generated-sources`. To add a genre, add
it to `genres.json` and build again.

Each time the jar is created, `jeka-src/Signing.java` writes next to it `libraries.json`, the list of the libraries that it
embeds with their SHA-256, and `libraries.json.p7s`, its detached CMS signature (DER). The password of `signing/key.pem` is
read from the `SIGNING_PASSWORD` environment variable. To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
