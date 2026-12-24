package library;

/** What the API shows of a loan. */
record LoanResponse(long id, long bookId, String borrower, boolean returned) {
}
