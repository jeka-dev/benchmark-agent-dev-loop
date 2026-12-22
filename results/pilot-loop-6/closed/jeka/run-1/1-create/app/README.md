# Library API

Spring Boot REST API managing books and loans, stored with JPA in an in-memory H2 database (data is lost on restart).

Java 21, built with [JeKa](https://jeka.dev). `./jeka` downloads the JDK and JeKa if they are missing.

```shell
./jeka project: test pack     # run the tests, then create the runnable jar in jeka-output/
./jeka -p                     # run the application on port 8080
```

| Request                                        | Success | Errors                                                  |
|------------------------------------------------|---------|---------------------------------------------------------|
| `POST /books` `{"title": "", "author": ""}`    | 201     | 400 invalid title or author                             |
| `GET /books`                                   | 200     |                                                         |
| `GET /books/{id}`                              | 200     | 404 unknown book                                        |
| `POST /books/{id}/loans` `{"borrower": ""}`    | 201     | 400 invalid borrower, 404 unknown book, 409 on loan     |
| `POST /loans/{id}/return`                      | 200     | 404 unknown loan, 409 already returned                  |

Text values must not be blank, and are limited to 255 characters.

More build commands are in [AGENTS.md](AGENTS.md).
