# Library API

Spring Boot REST API for books and loans (Java 21, JPA, in-memory H2). Data is lost on restart.

    ./gradlew build                     # compile, test, package
    java -jar build/libs/library.jar    # listens on port 8080

| Method | Path                | Body                  | Success | Errors        |
|--------|---------------------|-----------------------|---------|---------------|
| POST   | /books              | `{"title","author"}`  | 201     | 400           |
| GET    | /books              |                       | 200     |               |
| GET    | /books/{id}         |                       | 200     | 404           |
| POST   | /books/{id}/loans   | `{"borrower"}`        | 201     | 400, 404, 409 |
| POST   | /loans/{id}/return  |                       | 200     | 404, 409      |
| GET    | /books/export       |                       | 200     |               |
| POST   | /books/import       | `text/csv`            | 201     | 400           |

Title, author and borrower are limited to 255 characters (400 if longer).

## CSV

Files are UTF-8. Export columns are `id,title,author,available`. An import starts with `title,author`
and is all or nothing: a blank or missing value, an extra column or an empty line rejects the whole file.

    curl localhost:8080/books/export -o books.csv
    curl -H 'Content-Type: text/csv' --data-binary @new-books.csv localhost:8080/books/import
