package com.example.library;

public record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
}
