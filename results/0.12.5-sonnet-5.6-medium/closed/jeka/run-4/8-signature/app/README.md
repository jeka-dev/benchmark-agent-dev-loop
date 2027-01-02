# Library API

Spring Boot REST API for books and loans, on an in-memory H2 database (data is lost on restart). Java 21.

```shell
jeka project: build --clean   # run the tests and create jeka-output/work.jar
jeka project: runJar          # run it on port 8080 (or: java -jar jeka-output/work.jar)
```

| Request                   | Body                  | Success | Errors             |
|---------------------------|-----------------------|---------|--------------------|
| `POST /books`             | `{"title", "author"}` | 201     | 400, 422           |
| `GET /books`              |                       | 200     |                    |
| `GET /books/export`       |                       | 200     |                    |
| `POST /books/import`      | CSV `title,author`    | 201     | 400, 415, 422      |
| `GET /books/{id}`         |                       | 200     | 404                |
| `GET /genres`             |                       | 200     |                    |
| `POST /books/{id}/loans`  | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409           |

CSV is UTF-8 (an import may declare another charset in its `Content-Type`). An import is all or nothing: a wrong
header or a line with more than two values gives a 400; a missing or blank value, including an empty line, gives a 422.

Title, author and borrower are limited to 255 characters (400 beyond).

A missing or blank value gives a 422; other invalid requests, such as malformed JSON, give a 400.

A borrower can have at most 3 books on loan at a time (409 beyond). Borrower names are compared ignoring case.

The build embeds the `book*.svg` icons of Bootstrap Icons 1.11.3, served at `/icons/{name}`, with their list at
`/icons/index.json` (see `jeka-src/Custom.java`). The first build downloads them, then they are cached in `.jeka-work`.

The genres are described in `catalog/genres.json`. The build validates it against `catalog/genres.schema.json` and
generates the `Genre` enum from it (see `jeka-src/GenreEnumGenerator.java`), so adding a genre only needs a rebuild.

Each build of the jar also writes `jeka-output/libraries.json`, the SHA-256 of the libraries it embeds, and its
detached CMS signature `libraries.json.p7s`, made with `signing/key.pem`. The password of the key is read from
`SIGNING_PASSWORD` (default: `library-demo`). To verify the signature:

```shell
cd jeka-output
openssl cms -verify -binary -inform DER -in libraries.json.p7s -content libraries.json \
    -CAfile ../signing/certificate.pem -purpose any -out /dev/null
```

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
