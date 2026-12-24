package com.example.library;

public record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {

    static LoanResponse from(Loan loan) {
        // Reading the id of a lazy association does not load the book.
        return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
    }
}
