# Library

REST API managing books and loans. Java 21, Spring Boot, JPA on an in-memory H2 database (data is lost on shutdown).

```shell
./jeka project: build --clean                  # run the tests and create the jar
java -jar jeka-output/org.example.library.jar  # start on port 8080
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, CSV `id,title,author,available` | |
| `POST /books/import` | CSV `title,author` | 201, `{"imported"}` | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower limit reached, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |
| `GET /genres` | | 200 | |

A missing or blank value gives 422; any other invalid request gives 400. Text fields are limited to 255 characters.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`, and
generates the `Genre` enum from it: to add a genre, add it to this file and build again.

The build downloads the `book*` icons of [Bootstrap Icons](https://icons.getbootstrap.com) (see `jeka-src/Custom.java`) and embeds them in
the jar: `GET /icons/book.svg` returns an icon, and `GET /icons/index.json` the names of all of them.

Next to the jar, the build writes `libraries.json`, the list of the libraries it embeds with their SHA-256, and
`libraries.json.p7s`, its detached CMS signature. The password of `signing/key.pem` is taken from the environment variable
`SIGNING_PASSWORD` (`library-demo` by default). To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
