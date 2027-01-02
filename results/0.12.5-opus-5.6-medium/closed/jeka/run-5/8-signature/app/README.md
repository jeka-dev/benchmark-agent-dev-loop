# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev) and Java 21; see [AGENTS.md](AGENTS.md) for all build commands.

```shell
./jeka project: build --clean   # run the tests and create jeka-output/work.jar
java -jar jeka-output/work.jar  # listen on port 8080
```

| Request                                               | Success | Errors        |
|-------------------------------------------------------|---------|---------------|
| `POST /books` `{"title": "...", "author": "..."}`     | 201     | 400, 422      |
| `GET /books`                                          | 200     |               |
| `GET /books/{id}`                                     | 200     | 404           |
| `GET /books/export` (CSV)                             | 200     |               |
| `POST /books/import` (`text/csv`, `title,author`)     | 201     | 400, 422      |
| `POST /books/{id}/loans` `{"borrower": "..."}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`                             | 200     | 404, 409      |
| `GET /genres`                                         | 200     |               |

A missing or blank value gets 422. Other invalid requests get 400: malformed content, or `title`, `author` or
`borrower` over 255 characters.

A borrower can have at most 3 books on loan at the same time (409 beyond). Names are compared ignoring case.

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

An import creates all the books of the file, or none if a line is invalid. Empty lines are ignored.

## Icons

The build downloads [Bootstrap Icons](https://icons.getbootstrap.com), checks the SHA-256 of the archive, and embeds the
`book*.svg` icons in the jar (see `jeka-src/Custom.java`). The archive is kept in `.jeka-work`, so only the first build
needs the network for it. The application serves the icons at `/icons/<name>.svg`, and their names at
`/icons/index.json`.

## Genres

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`,
and generates the `Genre` enum from it (see `jeka-src/GenreGenerator.java`): to add a genre, add it to this file and
build again.

## Signed list of libraries

Each time it creates the jar, the build also writes in `jeka-output` (see `jeka-src/LibrariesSigner.java`):

- `libraries.json`: the name and the SHA-256 of each library embedded in the jar
- `libraries.json.p7s`: its detached CMS signature (DER), made with `signing/key.pem` and `signing/certificate.pem`

The password of the key is read from the environment variable `SIGNING_PASSWORD`, by default `library-demo`. To check
the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
