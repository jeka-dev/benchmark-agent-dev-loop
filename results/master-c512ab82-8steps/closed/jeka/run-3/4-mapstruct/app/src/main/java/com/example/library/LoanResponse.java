package com.example.library;

public record LoanResponse(long id, long bookId, String borrower, boolean returned) {
}
