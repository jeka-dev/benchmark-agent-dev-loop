# Library API

Spring Boot REST API to manage books and loans (Java 21, JPA, in-memory H2).

```sh
mvn clean package                     # build and run the tests
java -jar target/library-1.0.0.jar    # listen on http://localhost:8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201, `{"imported"}` | 400, 422 (nothing is imported) |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /genres` | | 200 | |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}` | | 200, `image/svg+xml` | 404 |

A missing or blank value is a 422; other invalid input is a 400.
A borrower can have at most 3 books on loan at once (409 beyond that); names are compared ignoring case.

Text fields are limited to 255 characters (400 beyond that). Data is lost on shutdown.

## Icons

The `fetch-icons` execution in `pom.xml` downloads Bootstrap Icons during the build, checks its SHA-256 and
embeds the `book*.svg` icons with a generated `index.json`. The first build, and any build after `clean`,
therefore needs access to github.com. To upgrade, change `icons.url` and `icons.sha256` together.

## Genres

To add a genre, add it to `catalog/genres.json` and rebuild. The `generate-genres` execution in `pom.xml` runs
`src/build/generate-genres.groovy`, which checks the file against `catalog/genres.schema.json` and generates the
`Genre` enum in `target/generated-sources/genres`. An invalid file, or a code used twice, fails the build.

## Signed list of libraries

Each build of the jar also writes, next to it, `libraries.json` (name and SHA-256 of each embedded library) and
`libraries.json.p7s`, its detached CMS signature. The `sign-libraries` execution in `pom.xml` runs
`src/build/sign-libraries.groovy`, using `signing/key.pem` and `signing/certificate.pem`. Set the environment variable
`SIGNING_PASSWORD` to the password of the key if it is not the default one. To check a delivery:

```sh
openssl cms -verify -binary -inform DER -in libraries.json.p7s -content libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```
