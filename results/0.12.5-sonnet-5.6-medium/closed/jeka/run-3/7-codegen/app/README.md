# work

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Library API

A REST API for books and loans (Spring Boot, JPA, in-memory H2, Java 21).

    jeka project: build --clean               # test and create the jar
    java -jar jeka-output/com.example.library.jar   # serves http://localhost:8080

Without a local Java installation, use `jeka project: runJar`.

| Request | Result |
|---|---|
| `POST /books` `{"title","author"}` | 201, 400, 422 |
| `GET /books` | 200 |
| `GET /books/{id}` | 200, 404 |
| `POST /books/{id}/loans` `{"borrower"}` | 201, 400, 404, 409, 422 |
| `POST /loans/{id}/return` | 200, 404, 409 |
| `GET /books/export` | 200, `text/csv`: `id,title,author,available` |
| `POST /books/import` `text/csv`, first line `title,author` | 201 `{"imported"}`, 400, 422 (nothing imported) |

422: a value is missing or blank. 400: any other invalid request. A borrower (name compared ignoring case) can have
at most 3 books on loan: a further loan gets 409.

## Icons

`GET /icons/index.json` lists the embedded icons, served at `GET /icons/{name}`. They are the `book*.svg` files of
[Bootstrap Icons](https://icons.getbootstrap.com) 1.11.3 (MIT license). The build downloads and checks them
(`jeka-src/Custom.java`): the first build needs an access to github.com.

## Genres

`GET /genres` returns the genres of `catalog/genres.json`, as `{"code", "label", "shelf", "minAge"}`. The build checks
this file against `catalog/genres.schema.json`, and generates the `Genre` enum from it (`jeka-src/GenreGenerator.java`).
To add a genre, add it to the file and build again.
