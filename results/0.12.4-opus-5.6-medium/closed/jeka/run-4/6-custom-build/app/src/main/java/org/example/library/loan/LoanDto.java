package org.example.library.loan;

/** A loan, as returned by the API. */
public record LoanDto(Long id, Long bookId, String borrower, boolean returned) {
}
