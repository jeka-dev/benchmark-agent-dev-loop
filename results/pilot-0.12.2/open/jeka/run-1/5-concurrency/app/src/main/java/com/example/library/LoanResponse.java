package com.example.library;

record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
}
