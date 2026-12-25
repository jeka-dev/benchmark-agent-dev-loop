package com.example.library.loan;

/** A loan as the API shows it. */
public record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
}
