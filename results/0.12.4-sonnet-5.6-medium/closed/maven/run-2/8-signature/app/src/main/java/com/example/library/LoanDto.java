package com.example.library;

/** A loan as the API shows it. */
public record LoanDto(Long id, Long bookId, String borrower, boolean returned) {
}
