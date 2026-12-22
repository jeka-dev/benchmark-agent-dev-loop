package com.example.library.loan;

record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
}
