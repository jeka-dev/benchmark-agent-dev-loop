# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2).

    ./gradlew build                        # compile, test, package
    java -jar build/libs/library-1.0.0.jar # listens on port 8080

| Method and path | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201 | 400, 422 (nothing imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /genres` | | 200 | |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}.svg` | | 200 | 404 |

A missing or blank value gives 422; any other invalid request (malformed JSON or CSV, wrong CSV header) gives 400.

A borrower can have at most 3 books on loan at the same time (409 beyond that). Names are compared ignoring case.

Text fields are limited to 255 characters (400 beyond that). Data is lost when the application stops.

The icons come from [Bootstrap Icons](https://icons.getbootstrap.com). The `fetchIcons` Gradle task downloads them during the build, checks the archive's SHA-256 and packages them in the jar, so the first build (and any build after `clean`) needs network access.

The genres come from `catalog/genres.json`. During the build, the `generateGenres` task (in `buildSrc`) validates it against `catalog/genres.schema.json` and generates the `Genre` enum. To add a genre, edit `genres.json` and rebuild.

Each time the jar is built, the `signLibraries` task writes two files next to it: `libraries.json`, the embedded libraries with their SHA-256, and `libraries.json.p7s`, its detached CMS signature (DER). The key in `signing/` is decrypted with the password in the `SIGNING_PASSWORD` environment variable (`library-demo` if not set). To check the signature:

    openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s \
        -content build/libs/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
