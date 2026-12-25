# work

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Library API

REST API for books and loans, on an in-memory H2 database (data is lost on restart). Requires no installed JDK: JeKa downloads Java 21.

```shell
./jeka project: build --clean   # run the tests and create jeka-output/work.jar
./jeka project: runJar          # start on port 8080
```

`java -jar jeka-output/work.jar` also works with a Java 21 installation.

| Request | Body | Success | Errors |
|---|---|---|---|
| `POST /books` | `{"title","author"}` | 201 | 400, 422 |
| `GET /books` | | 200 | |
| `GET /books/{id}` | | 200 | 404 |
| `POST /books/{id}/loans` | `{"borrower"}` | 201 | 400, 404, 409, 422 |
| `POST /loans/{id}/return` | | 200 | 404, 409 |
| `GET /books/export` | | 200 (`text/csv`) | |
| `POST /books/import` | `text/csv`, header `title,author` | 201 | 400, 422 (nothing imported) |

A missing or blank value, or a missing body, gets 422. Other invalid content gets 400, including `title`, `author` or `borrower` longer than 255 characters.

A borrower can have at most 3 books on loan (409 beyond). Borrower names are compared ignoring case.

## Icons

Each build embeds the `book*.svg` icons of Bootstrap Icons 1.11.3 (MIT licence), served at `/icons/<name>.svg`, with their names at `/icons/index.json`. See `jeka-src/Custom.java`.

The first build downloads the zip from GitHub and keeps it in `.jeka-work/downloads`. The build fails if its SHA-256 is not the expected one.

## Genres

`GET /genres` returns the genres of `catalog/genres.json`, in the order of the file. To add one, edit this file and build again.

Each build validates the file against `catalog/genres.schema.json`, checks that the codes are unique, and generates the `Genre` enum in `jeka-output/generated-sources`. An invalid file fails the build. See `jeka-src/GenreEnumGenerator.java`.

## Signed list of libraries

Each time the jar is built, `libraries.json` (name and SHA-256 of each embedded library) and its detached signature `libraries.json.p7s` are written next to it. The key password is read from `SIGNING_PASSWORD` (default `library-demo`). See `jeka-src/LibraryListSigner.java`.

Deliver the three files together. To verify the signature:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```
