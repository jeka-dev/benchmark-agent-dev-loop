# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2).

```
./gradlew build                    # compile, test, package
java -jar build/libs/library.jar   # listens on port 8080
```

The build downloads the Bootstrap icons named `book*.svg` (task `fetchIcons`, checked against a SHA-256) and embeds
them in the jar with an `index.json`. The first build, and any build after `clean`, therefore needs network access.

The genres are described in `catalog/genres.json`. The build (task `generateGenres`) validates this file against
`catalog/genres.schema.json` and generates the `Genre` enum from it: to add a genre, edit the file and rebuild.

Next to the jar, the build writes `libraries.json` (name and SHA-256 of each embedded library) and its detached CMS
signature `libraries.json.p7s` (task `signLibraries`), made with the key in `signing/`. The environment variable
`SIGNING_PASSWORD` gives the password of this key. To check a delivery:

```
openssl cms -verify -binary -inform DER -in libraries.json.p7s -content libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```

| Method | Path | Success | Errors |
|---|---|---|---|
| POST | `/books` | 201 | 400, 422 |
| GET | `/books` | 200 | |
| GET | `/books/{id}` | 200 | 404 |
| GET | `/books/export` (`text/csv`) | 200 | |
| POST | `/books/import` (`text/csv`, header `title,author`) | 201 | 400, 415, 422 |
| POST | `/books/{id}/loans` | 201 | 400, 404, 409, 422 |
| POST | `/loans/{id}/return` | 200 | 404, 409 |
| GET | `/genres` | 200 | |
| GET | `/icons/index.json`, `/icons/{name}.svg` | 200 | 404 |

A missing or blank value gives 422; malformed requests give 400. A borrower can have at most 3 books on
loan at the same time (409 beyond that); names are compared ignoring case.

An import is all or nothing: one invalid line rejects the whole file. Empty lines are ignored.

Text fields are limited to 255 characters (400 beyond that). Data is lost on shutdown.
