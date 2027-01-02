# Library API

Java 21, Spring Boot, JPA, in-memory H2. Data is lost on restart.

    ./gradlew build                        # compile, test, package
    java -jar build/libs/library-1.0.0.jar # serves on http://localhost:8080

Each build of the jar also writes, in `build/libs`, `libraries.json` (the embedded libraries and their
SHA-256) and its detached CMS signature `libraries.json.p7s`. The key in `signing/` is decrypted with
`SIGNING_PASSWORD`, or the demo password when that is not set. To verify a delivery:

    openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s \\
        -content build/libs/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| POST | /books | `{"title","author"}` | 201 | 400, 422 |
| GET | /books | | 200 | |
| GET | /books/{id} | | 200 | 404 |
| POST | /books/{id}/loans | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| POST | /loans/{id}/return | | 200 | 404, 409 |
| GET | /genres | | 200 | |
| GET | /books/export | | 200 (`text/csv`) | |
| POST | /books/import | `text/csv` | 201 | 400, 415, 422 |

`GET /icons/<name>.svg` returns a book icon and `GET /icons/index.json` lists their names. The build
downloads them from Bootstrap Icons 1.11.3 (MIT licence) and checks the archive's SHA-256, so the
first build, and any build after `clean`, needs access to github.com.

`GET /genres` lists the genres. They come from `catalog/genres.json`: the build validates it against
`catalog/genres.schema.json`, rejects repeated codes, and generates the `Genre` enum from it. To add
a genre, edit the JSON file and build again.

CSV is UTF-8. An import needs the header `title,author` and is all or nothing: a blank or
over-long value, a blank line, a wrong number of columns or malformed CSV rejects the whole file.

Title, author and borrower are limited to 255 characters (400 beyond that).

A missing or blank value (including an absent body or empty CSV file) gets 422. Other invalid
input gets 400. A borrower, compared ignoring case, can have at most 3 books on loan (then 409).
