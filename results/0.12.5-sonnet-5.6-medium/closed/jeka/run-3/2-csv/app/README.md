# work

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Library API

A REST API for books and loans (Spring Boot, JPA, in-memory H2, Java 21).

    jeka project: build --clean               # test and create the jar
    java -jar jeka-output/com.example.library.jar   # serves http://localhost:8080

Without a local Java installation, use `jeka project: runJar`.

| Request | Result |
|---|---|
| `POST /books` `{"title","author"}` | 201, 400 |
| `GET /books` | 200 |
| `GET /books/{id}` | 200, 404 |
| `POST /books/{id}/loans` `{"borrower"}` | 201, 400, 404, 409 |
| `POST /loans/{id}/return` | 200, 404, 409 |
| `GET /books/export` | 200, `text/csv`: `id,title,author,available` |
| `POST /books/import` `text/csv`, first line `title,author` | 201 `{"imported"}`, 400 (nothing imported) |
