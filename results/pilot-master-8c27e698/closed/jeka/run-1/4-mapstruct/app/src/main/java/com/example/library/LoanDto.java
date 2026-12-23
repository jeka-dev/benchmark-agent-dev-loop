package com.example.library;

/** A loan, as returned by the API. */
public record LoanDto(Long id, Long bookId, String borrower, boolean returned) {
}
