# Library API

REST API managing books and loans. Spring Boot, JPA, in-memory H2 (data is lost on shutdown), Java 21.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar  # needs Java 21+; or './jeka project: runJar'
```

The application listens on port 8080.

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv`: `id,title,author,available` | |
| `POST /books/import` | `text/csv`: `title,author` | 201, `{"imported"}` | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower limit reached, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |

A missing or blank value gives 422; other invalid requests give 400, e.g. malformed content or a text over 255 characters.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.

CSV is UTF-8, with the header as first line. The import skips empty lines.

## Icons

`GET /icons/<name>.svg` serves the book icons of [Bootstrap Icons](https://icons.getbootstrap.com), and
`GET /icons/index.json` the array of their names. They are not in the sources: the `embed-icons` task of the build
(`jeka-src/Custom.java`) downloads them, checks the SHA-256 of the archive, and embeds them in the jar. The archive is
kept in `.jeka-work`, so only the first build needs to download it.

## Genres

`GET /genres` lists the genres described in `catalog/genres.json`. To add one, add it to this file: the build validates
it against `catalog/genres.schema.json`, then generates the `Genre` enum from it (`jeka-src/GenreGenerator.java`).

## Signed list of libraries

Creating the jar also creates, next to it, `libraries.json`, the names and SHA-256 of the libraries it embeds, and
`libraries.json.p7s`, its detached CMS signature (`jeka-src/LibrarySigner.java`). The environment variable
`SIGNING_PASSWORD` gives the password of `signing/key.pem`. To check the signature:

```shell
openssl cms -verify -binary -inform DER -in libraries.json.p7s -content libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
