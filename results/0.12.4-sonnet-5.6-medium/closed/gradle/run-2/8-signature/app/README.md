# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2).

```sh
./gradlew build                      # compile, test, package
java -jar build/libs/library.jar     # serves http://localhost:8080
```

| Method and path            | Success | Errors   |
|----------------------------|---------|----------|
| `POST /books`              | 201     | 400, 422 |
| `GET /books`               | 200     |          |
| `GET /books/{id}`          | 200     | 404      |
| `POST /books/{id}/loans`   | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  | 200     | 404, 409 |
| `GET /books/export`        | 200     |          |
| `POST /books/import`       | 201     | 400, 422 |

CSV is UTF-8. Export writes `id,title,author,available`; import expects `title,author`, so an
export cannot be imported unchanged. Import is all-or-nothing, and an empty line counts as a
line with a blank title and author.

```sh
curl localhost:8080/books/export
curl -H 'Content-Type: text/csv' --data-binary @books.csv localhost:8080/books/import
```

`title`, `author` and `borrower` are limited to 255 characters (400 beyond that).
A missing or blank value, including an empty request body, gets 422. Other invalid input gets 400.
A borrower can have at most 3 books on loan (409 beyond that). Names are compared ignoring case,
but otherwise exactly, so surrounding spaces make a different name.
Data is lost when the application stops.

## Icons

The build's `fetchIcons` task downloads Bootstrap Icons 1.11.3 from GitHub, checks its SHA-256, and
packages the `book*.svg` icons into the jar with a list of their names. They are served at
`/icons/<name>.svg` and `/icons/index.json`. Building after `clean` needs network access.
Bootstrap Icons is MIT licensed.

## Genres

`GET /genres` lists the genres described in `catalog/genres.json`. To add one, edit that file and
rebuild: the `generateGenres` task validates it against `catalog/genres.schema.json`, checks that codes
are unique, and generates the `Genre` enum under `build/`.

## Signed library list

Whenever the jar is built, the `signLibraries` task writes two more files next to it in `build/libs`:
`libraries.json` (name and SHA-256 of each library in `BOOT-INF/lib`) and `libraries.json.p7s`, its
detached CMS signature (DER, SHA-256 with RSA, certificate included). The key is `signing/key.pem`;
its password is read from `SIGNING_PASSWORD`, and defaults to `library-demo`.

```sh
openssl cms -verify -binary -inform DER -in build/libs/libraries.json.p7s \
  -content build/libs/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```
