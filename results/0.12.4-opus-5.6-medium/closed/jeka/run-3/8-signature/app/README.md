# Library API

REST API to manage books and loans: Java 21, Spring Boot, JPA, in-memory H2 (data is lost on shutdown).

```shell
./jeka project: build --clean                      # run the tests and create the jar
java -jar jeka-output/org.example.library.jar      # listen on http://localhost:8080
```

| Request                   | Body                  | Success | Errors        |
|---------------------------|-----------------------|---------|---------------|
| `POST /books`             | `title`, `author`     | 201     | 400, 422      |
| `GET /books`              |                       | 200     |               |
| `GET /books/{id}`         |                       | 200     | 404           |
| `GET /books/export`       |                       | 200     |               |
| `POST /books/import`      | CSV: `title,author`   | 201     | 400, 422      |
| `POST /books/{id}/loans`  | `borrower`            | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return` |                       | 200     | 404, 409      |
| `GET /genres`             |                       | 200     |               |
| `GET /icons/index.json`   |                       | 200     |               |
| `GET /icons/{name}`       |                       | 200     | 404           |

A missing or blank value gets 422; any other invalid request gets 400. Text fields are limited to 255 characters.
A borrower (ignoring case) can have at most 3 books on loan: a further loan gets 409.

An import is all or nothing: one invalid line rejects the whole file.

```shell
curl localhost:8080/books/export -o books.csv
curl localhost:8080/books/import -H 'Content-Type: text/csv' --data-binary @new-books.csv
```

The icons come from [Bootstrap Icons](https://github.com/twbs/icons). The build downloads them, checks their SHA-256 and
embeds them in the jar (`jeka-src/Icons.java`). The archive is kept in `.jeka-work`, so only the first build needs it online.

The genres are described in `catalog/genres.json`. The build validates it against `catalog/genres.schema.json`, and
generates the `Genre` enum from it (`jeka-src/Genres.java`): to add a genre, add it to this file and build again.

Beside the jar, the build writes `libraries.json`, the SHA-256 of each library it embeds, and its detached CMS signature
`libraries.json.p7s` (`jeka-src/Libraries.java`). The environment variable `SIGNING_PASSWORD` gives the password of
`signing/key.pem` (`library-demo` by default). To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
    -CAfile signing/certificate.pem -purpose any -out /dev/null
```

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).
