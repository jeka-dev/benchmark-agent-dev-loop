# Library API

Spring Boot REST API managing books and loans, with JPA on an in-memory H2 database (data is lost on shutdown).
Built with [JeKa](https://jeka.dev); more build commands are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                   # run the tests and create the jar
java -jar jeka-output/org.example.library.jar   # start on port 8080 (Java 21)
./jeka project: runJar                          # same, with the JDK downloaded by JeKa
```

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title", "author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/export` | | 200, `text/csv` | |
| `POST /books/import` | `text/csv`, first line `title,author` | 201 | 400, 422 (nothing is imported) |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /genres` | | 200 | |
| `GET /icons/index.json` | | 200, names of the icons | |
| `GET /icons/{name}` | | 200, `image/svg+xml` | 404 |

A missing or blank value gets 422. Other invalid requests get 400: malformed content, or a text over 255 characters.

A borrower can have at most 3 books on loan at the same time (409 beyond). Names are compared ignoring case.

The icons whose name starts with `book` come from [Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3. The build
(`jeka-src/Custom.java`) downloads them, verifies their SHA-256 and embeds them in the jar: they are not in the sources.
The archive is kept in `.jeka-work`, so only the first build downloads it.

The genres are described in `catalog/genres.json`. The build (`jeka-src/GenreGenerator.java`) validates this file against
`catalog/genres.schema.json` and generates the `Genre` enum from it: to add a genre, add it to the file and build again.

Beside the jar, the build (`jeka-src/LibrariesSigner.java`) writes `libraries.json`, the SHA-256 of each library embedded
in it, and `libraries.json.p7s`, its detached CMS signature made with the key of `signing/`. The environment variable
`SIGNING_PASSWORD` gives the password of this key (`library-demo` by default). To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
