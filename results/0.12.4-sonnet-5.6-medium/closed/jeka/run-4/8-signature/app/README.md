# library

REST API to manage books and loans (Java 21, Spring Boot, JPA, in-memory H2). Data is lost on restart.

```shell
jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar   # listen on port 8080 (needs Java 21)
jeka project: runJar                         # same, with the JDK managed by JeKa
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | 200 | |
| `GET /books/export` (CSV) | 200 | |
| `POST /books/import` (`text/csv`) | 201 | 400, 415, 422 |
| `GET /books/{id}` | 200 | 404 |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | 200 | 404, 409 |
| `GET /genres` | 200 | |

A missing or blank value is refused with 422. A malformed request is refused with 400, as are `title`, `author` and
`borrower` values longer than 255 characters.

A borrower (name compared ignoring case) can have at most 3 books on loan: further loans get 409.
Loans are serialized inside the application, so this holds for a single instance per database.

The jar embeds the `book*.svg` icons of [Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3, served at
`/icons/<name>`, with their names at `/icons/index.json`. The build downloads them (see `jeka-src/Custom.java`),
so the first one needs access to github.com.

Each build of the jar writes `libraries.json` next to it (the embedded libraries and their SHA-256) and its detached
CMS signature `libraries.json.p7s`, made with the key and certificate of `signing/` (see `jeka-src/LibrarySigner.java`).
Set `SIGNING_PASSWORD` to the password of the key (default: `library-demo`). To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`,
then generates the `Genre` enum from it (see `jeka-src/GenreGenerator.java`): rebuild after a change.

CSV import expects the header `title,author`, and UTF-8 unless the content type names another charset.
It is all or nothing: an invalid line, including an empty one, rejects the whole file.

Built with [JeKa](https://jeka.dev); see [AGENTS.md](AGENTS.md).
