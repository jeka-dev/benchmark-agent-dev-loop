Add CSV export and import of the books, using the Apache Commons CSV library:

- `GET /books/export`: 200, content type `text/csv`, UTF-8. First line `id,title,author,available`, then one line per book. Values holding a comma, a quote or a line break are quoted as usual in CSV.
- `POST /books/import` with a `text/csv` body whose first line is `title,author`: creates the books, 201, returns `{"imported": <number of books>}`. If any line has a blank title or author, nothing is imported: 400.

Cover it with tests, make all tests pass, and build the runnable jar again.
