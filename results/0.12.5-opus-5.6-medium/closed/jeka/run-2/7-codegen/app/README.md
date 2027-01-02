# Library API

Spring Boot REST API managing books and loans, stored in an in-memory H2 database (data is lost on shutdown).

Requires only the bundled `./jeka` wrapper (`jeka.ps1` on Windows): it downloads JeKa and the Java 21 JDK if needed.

```shell
./jeka project: build --clean                      # run the tests and create the runnable jar
java -jar jeka-output/com.example.library.jar      # start on http://localhost:8080 (Java 21+)
./jeka project: runJar                             # same, without a local Java
```

| Request | Success | Errors |
|---|---|---|
| `POST /books` `{"title", "author"}` | 201 | 422 missing or blank value |
| `GET /books` | 200 | |
| `GET /books/{id}` | 200 | 404 |
| `GET /books/export` (CSV: `id,title,author,available`) | 200 | |
| `POST /books/import` (`text/csv` body: `title,author`) | 201 `{"imported"}` | 422 missing or blank value, 400 malformed CSV; nothing is imported |
| `POST /books/{id}/loans` `{"borrower"}` | 201 | 422 missing or blank borrower, 404, 409 already on loan or borrower limit reached |
| `POST /loans/{id}/return` | 200 | 404, 409 already returned |
| `GET /genres` | 200 | |

A borrower can have at most 3 books on loan at the same time; names are compared ignoring case.

Malformed requests, and text fields over 255 characters, get 400.

The genres are described in `catalog/genres.json`. The build validates this file against `catalog/genres.schema.json`,
then generates the `Genre` enum from it (see `jeka-src/GenreGenerator.java`): to add a genre, add it to this file and
build again.

The build also embeds the `book*.svg` icons of [Bootstrap Icons](https://icons.getbootstrap.com), served at
`/icons/<name>.svg`, and the list of their names, at `/icons/index.json`. The task is in `jeka-src/Custom.java`: it
downloads the icons on the first build, then keeps them in `.jeka-work`.

Build commands and project conventions are in [AGENTS.md](AGENTS.md).
