package com.example.library;

public record LoanDto(Long id, Long bookId, String borrower, boolean returned) {
}
