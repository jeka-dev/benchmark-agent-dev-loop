# Library

REST API to manage a library (books and loans): Spring Boot, JPA, in-memory H2 database, Java 21.
Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

```shell
./jeka project: build --clean                    # run the tests and create the jar
java -jar jeka-output/com.example.library.jar    # run on port 8080 (requires Java 21)
```

| Request                    | Body                | Success | Errors        |
|----------------------------|---------------------|---------|---------------|
| `POST /books`              | `{title, author}`   | 201     | 400, 422      |
| `GET /books`               |                     | 200     |               |
| `GET /books/{id}`          |                     | 200     | 404           |
| `GET /books/export`        |                     | 200 CSV |               |
| `POST /books/import`       | CSV: `title,author` | 201     | 400, 422      |
| `POST /books/{id}/loans`   | `{borrower}`        | 201     | 400, 404, 409, 422 |
| `POST /loans/{id}/return`  |                     | 200     | 404, 409      |
| `GET /genres`              |                     | 200     |               |

- 422: a required value is missing or blank. 400: the request is invalid for another reason (malformed, value too long...).
- A borrower can have at most 3 books on loan at the same time (409 beyond). Borrower names are compared ignoring case.

`GET /icons/<name>.svg` serves the book icons of [Bootstrap Icons](https://icons.getbootstrap.com), and
`GET /icons/index.json` lists their names. The build downloads and embeds them: see `jeka-src/Custom.java`.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`,
and generates the `Genre` enum from it (see `jeka-src/GenreGenerator.java`): to add a genre, add it to this file.

Next to the jar, the build writes `libraries.json`, the SHA-256 of each library embedded in this jar, and
`libraries.json.p7s`, its detached CMS signature (see `jeka-src/LibrariesSigner.java`). It signs with `signing/key.pem`:
set the `SIGNING_PASSWORD` environment variable if the password of this key is not the default one. To verify:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json \
  -CAfile signing/certificate.pem -purpose any -out /dev/null
```
