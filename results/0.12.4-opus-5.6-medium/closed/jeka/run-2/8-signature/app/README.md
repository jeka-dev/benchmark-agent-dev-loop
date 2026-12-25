# Library API

Spring Boot REST API to manage books and loans, with JPA on an in-memory H2 database.
Built with [JeKa](https://jeka.dev) and Java 21. More build commands are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean      # run the tests and create jeka-output/work.jar
java -jar jeka-output/work.jar     # start on http://localhost:8080 (needs Java 21)
./jeka project: runJar             # same, with the JDK downloaded by JeKa
```

The jar is named after the project directory.

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | CSV with header `title,author` | 201 | 400, 422 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /genres` | | 200 | |

Texts are limited to 255 characters: longer ones are rejected with a 400.

CSV files are in UTF-8. An import creates all the books, or none if any line is invalid; empty lines are skipped.

A missing or blank value is rejected with a 422; other invalid requests get a 400.

A borrower can have at most 3 books on loan: a further loan gets a 409. Borrower names are compared ignoring case.

The API returns DTOs, mapped from the JPA entities by `BookMapper` and `LoanMapper`. MapStruct generates their
implementations during the build, in `jeka-output/generated-sources`.

The build downloads [Bootstrap Icons](https://icons.getbootstrap.com), verifies its checksum, and embeds the icons of
books in the jar (see `jeka-src/Custom.java`). They are served at `/icons/<name>.svg`, and `/icons/index.json` lists
their names. The download is kept in `.jeka-work`, so only the first build needs it.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`,
then generates the `Genre` enum from it (see `jeka-src/GenreGenerator.java`). To add a genre, add it to this file and
build again.

Once the jar is created, the build writes next to it `libraries.json`, the SHA-256 of each library it embeds, and
`libraries.json.p7s`, a detached CMS signature of this file (see `jeka-src/LibrariesSigner.java`). The key is
`signing/key.pem`; its password is read from the `SIGNING_PASSWORD` environment variable, `library-demo` by default.
To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
