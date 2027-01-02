# Library API

Spring Boot REST API managing books and loans, stored with JPA in an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev) and Java 21; `./jeka` downloads both.

```shell
./jeka project: build --clean                 # run the tests and create the jar
java -jar jeka-output/com.example.library.jar # run on port 8080 (or: ./jeka project: runJar)
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `GET /books/export` | | 200, `text/csv` with `id,title,author,available` | |
| `POST /books/import` | `text/csv` with `title,author` | 201 | 400, 422; nothing is imported |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409 already on loan or borrower limit reached, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 already returned |
| `GET /genres` | | 200 | |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}.svg` | | 200 | 404 |

A missing or blank value gives 422; malformed requests and values over 255 characters give 400.

A borrower can have at most 3 books on loan at the same time. Borrower names are compared ignoring case.

The icons come from [Bootstrap Icons](https://icons.getbootstrap.com). The build downloads them, checks the SHA-256 of
the archive and embeds them in the jar: see `jeka-src/Custom.java`. The archive is kept in `.jeka-work`, so only the
first build needs the network for it.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`,
then generates the `Genre` enum from it (see `jeka-src/GenreGenerator.java`): to add a genre, add it to the file and
build again.

With the jar, the build creates `jeka-output/libraries.json`, the SHA-256 of each library embedded in the jar, and
`jeka-output/libraries.json.p7s`, its detached CMS signature (see `jeka-src/LibrariesSigner.java`). The key is
`signing/key.pem`; set its password in the environment variable `SIGNING_PASSWORD` (`library-demo` by default). To
verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
