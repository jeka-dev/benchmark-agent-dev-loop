# Library API

Spring Boot REST API managing books and loans (Java 21, JPA, in-memory H2: data is lost on shutdown).

```shell
./jeka project: build --clean                   # run the tests and create the jar
java -jar jeka-output/org.example.library.jar   # start on port 8080 (Java 21)
```

| Request                   | Body                 | Success | Errors        |
|---------------------------|----------------------|---------|---------------|
| `POST /books`             | `{"title","author"}` | 201     | 400, 422      |
| `GET /books`              |                      | 200     |               |
| `GET /books/export`       |                      | 200     |               |
| `POST /books/import`      | CSV `title,author`   | 201     | 400, 422      |
| `GET /books/{id}`         |                      | 200     | 404           |
| `POST /books/{id}/loans`  | `{"borrower"}`       | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                      | 200     | 404, 409      |
| `GET /genres`             |                      | 200     |               |
| `GET /icons/{name}.svg`   |                      | 200     | 404           |
| `GET /icons/index.json`   |                      | 200     |               |

- 422: a value is missing or blank. 400: any other invalid input (malformed JSON or CSV, text over 255 characters).
- Genres: to add one, edit `catalog/genres.json`. The build validates it and generates the `Genre` enum (`jeka-src/GenreGenerator.java`).
- Icons: the `book*` ones of Bootstrap Icons, downloaded by the build (`jeka-src/Custom.java`) and embedded in the jar.
- A borrower can have at most 3 books on loan at the same time (409 beyond). Names are compared ignoring case.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Signed list of libraries

Each build of the jar also creates, next to it, `libraries.json` (name and SHA-256 of each embedded library) and its
detached CMS signature `libraries.json.p7s`. The password of `signing/key.pem` is read from `SIGNING_PASSWORD`. To check:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
