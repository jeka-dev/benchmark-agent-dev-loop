# Library API

Spring Boot REST API managing books and loans (Java 21, JPA, in-memory H2), built with [JeKa](https://jeka.dev).

```shell
jeka project: build --clean                   # run the tests and create the jar
java -jar jeka-output/com.example.library.jar # listens on port 8080
```

| Request                   | Body                  | Success | Errors             |
|---------------------------|-----------------------|---------|--------------------|
| `POST /books`             | `{"title", "author"}` | 201     | 400, 422           |
| `GET /books`              |                       | 200     |                    |
| `GET /books/{id}`         |                       | 200     | 404                |
| `GET /books/export`       |                       | 200     |                    |
| `POST /books/import`      | CSV, `title,author`   | 201     | 400, 415, 422      |
| `POST /books/{id}/loans`  | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409           |

A missing or blank value gets 422. A borrower can have at most 3 books on loan (names are compared ignoring case).

Text fields are limited to 255 characters (400 beyond). Data is lost when the application stops.

The build downloads the `book*.svg` icons of Bootstrap Icons (see `jeka-src/Custom.java`), served at `/icons/<name>`,
with their list at `/icons/index.json`. The first build needs access to github.com.

`GET /genres` lists the genres of `catalog/genres.json`. The build validates this file against
`catalog/genres.schema.json` and generates the `Genre` enum from it (see `jeka-src/GenreSource.java`).

Each time the jar is built, `libraries.json` (SHA-256 of the embedded libraries) and its signature
`libraries.json.p7s` are written next to it, with the key of `signing/` (password: `SIGNING_PASSWORD`). To verify:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s \
  -content jeka-output/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```
