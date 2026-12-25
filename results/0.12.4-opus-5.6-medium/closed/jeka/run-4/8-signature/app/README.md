# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build --clean                      # run the tests and create the jar
java -jar jeka-output/org.example.library.jar      # listen on port 8080 (or: ./jeka project: runJar)
```

| Request                   | Body                | Success | Errors        |
|---------------------------|---------------------|---------|---------------|
| `POST /books`             | `title`, `author`   | 201     | 400, 422      |
| `GET /books`              |                     | 200     |               |
| `GET /books/{id}`         |                     | 200     | 404           |
| `GET /books/export`       |                     | 200     |               |
| `POST /books/import`      | CSV `title,author`  | 201     | 400, 422      |
| `POST /books/{id}/loans`  | `borrower`          | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                     | 200     | 404, 409      |
| `GET /genres`             |                     | 200     |               |

- 422: a value is missing or blank.
- 400: the request is invalid in another way, e.g. malformed, or a text longer than 255 characters.
- 409: the book is already on loan, the loan is already returned, or the borrower already has 3 books on loan
  (borrower names are compared ignoring case).

Export and import use `text/csv` in UTF-8. An import with an invalid line creates no book:

```shell
curl localhost:8080/books/export
curl -H "Content-Type: text/csv" --data-binary @books.csv localhost:8080/books/import
```

The build downloads [Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3 (checksum verified, kept in `.jeka-work`) and
embeds its `book*.svg` icons: see `jeka-src/Custom.java`. The application serves them at `/icons/<name>.svg`, and their
names at `/icons/index.json`.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`, and
generates the enum `Genre` from it (see `jeka-src/GenreGenerator.java`): to add a genre, only edit `genres.json`.

Each build of the jar also writes next to it `libraries.json`, the SHA-256 of the libraries it embeds, and
`libraries.json.p7s`, its detached CMS signature (see `jeka-src/LibrariesSigner.java`). The key is `signing/key.pem`; set
its password in the environment variable `SIGNING_PASSWORD` (`library-demo` by default). To verify the signature:

```shell
cd jeka-output
openssl cms -verify -binary -inform DER -in libraries.json.p7s -content libraries.json \
  -CAfile ../signing/certificate.pem -purpose any -out /dev/null
```

The API returns DTOs, mapped from the JPA entities by `BookMapper` and `LoanMapper`, which MapStruct implements during
the build.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
