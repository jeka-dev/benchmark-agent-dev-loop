Create a Spring Boot REST API to manage a library (books and loans), with JPA persistence on an in-memory H2 database, and tests. Use Java 21. Build it with {tool}, as a single runnable jar, and make the tests pass. Work in the current directory.

The API must follow this HTTP contract:

- The application listens on port 8080. Requests and responses are JSON. The library is empty at startup.
- `POST /books` with `{"title": "...", "author": "..."}` creates a book: 201, returns `{"id": <number>, "title": "...", "author": "...", "available": true}`. A missing or blank title or author: 400.
- `GET /books` lists all books: 200, returns a JSON array of books.
- `GET /books/{id}` returns a book: 200. Unknown id: 404.
- `POST /books/{id}/loans` with `{"borrower": "..."}` borrows a book: 201, returns `{"id": <number>, "bookId": <number>, "borrower": "...", "returned": false}`. The book then has `"available": false`. Book already on loan: 409. Unknown book: 404. Missing or blank borrower: 400.
- `POST /loans/{id}/return` returns a borrowed book: 200, returns the loan with `"returned": true`. The book is available again. Loan already returned: 409. Unknown loan: 404.
