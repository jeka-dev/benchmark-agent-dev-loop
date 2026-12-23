package app;

/** A loan, as exposed by the API. */
record LoanDto(long id, long bookId, String borrower, boolean returned) {
}
