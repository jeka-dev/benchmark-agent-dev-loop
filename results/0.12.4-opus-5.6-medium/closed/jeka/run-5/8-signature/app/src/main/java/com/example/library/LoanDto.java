package com.example.library;

public record LoanDto(long id, long bookId, String borrower, boolean returned) {
}
