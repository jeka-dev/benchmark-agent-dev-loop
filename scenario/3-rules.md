The rules change:

- A request refused because a value is missing or blank now gets 422 instead of 400, everywhere, CSV import included.
- A borrower can't have more than 3 books on loan at the same time: a further loan gets 409. Returning a book makes room for another one. Borrower names are compared ignoring case.

Update the tests accordingly, make all tests pass, and build the runnable jar again.
