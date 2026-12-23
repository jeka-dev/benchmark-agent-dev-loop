package org.example.library;

/** A loan, as returned by the API. */
public record LoanDto(long id, long bookId, String borrower, boolean returned) {
}
