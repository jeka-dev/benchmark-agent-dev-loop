# library

REST API to manage a library (books and loans): Spring Boot, JPA, in-memory H2, Java 21.

```shell
jeka project: build --clean                        # run the tests, create the jar
java -jar jeka-output/com.example.library.jar      # listens on port 8080
```

| Method and path            | Body                  | Success | Errors   |
|----------------------------|-----------------------|---------|----------|
| `POST /books`              | `{"title", "author"}` | 201     | 400, 422 |
| `GET /books`               |                       | 200     |          |
| `GET /books/export`        |                       | 200 (CSV) |        |
| `POST /books/import`       | CSV `title,author`    | 201     | 400, 415, 422 |
| `GET /books/{id}`          |                       | 200     | 404      |
| `POST /books/{id}/loans`   | `{"borrower"}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                       | 200     | 404, 409 |

A missing or blank value gets 422; a malformed request or an overlong value gets 400.
A borrower (name compared ignoring case) can have at most 3 books on loan; a further loan gets 409.

Title, author and borrower are limited to 255 characters. The CSV import creates either all the books or none. Data is lost when the application stops.

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Delivery

Deliver the jar with `libraries.json` (the libraries it embeds, with their SHA-256) and `libraries.json.p7s` (its
signature), all in `jeka-output`. Each build of the jar creates them, with the key and certificate of `signing/`.
Set the password of the key in `SIGNING_PASSWORD` (default: `library-demo`). To check the signature against the
certificate you trust:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s \
    -content jeka-output/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```

## Genres

`GET /genres` lists the genres, in the order of `catalog/genres.json`. To add one, edit this file and build again:
the build validates it against `catalog/genres.schema.json` (codes must also be unique) and generates the `Genre`
enum from it (see `jeka-src/GenreEnumGenerator.java`).

## Icons

`GET /icons/index.json` lists the embedded icons, and `GET /icons/<name>` returns one, such as `/icons/book.svg`.
They are the `book*.svg` files of [Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3 (MIT license). The build
downloads them (see `jeka-src/Custom.java`), checks their SHA-256, and keeps the archive in `.jeka-work`.
