package com.example.library.loan;

public record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
}
