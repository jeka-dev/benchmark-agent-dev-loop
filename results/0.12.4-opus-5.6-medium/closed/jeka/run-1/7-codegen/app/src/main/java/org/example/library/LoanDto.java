package org.example.library;

/** A loan, as exposed by the API. */
public record LoanDto(Long id, Long bookId, String borrower, boolean returned) {
}
