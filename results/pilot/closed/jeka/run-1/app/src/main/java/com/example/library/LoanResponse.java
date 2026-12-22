package com.example.library;

public record LoanResponse(long id, long bookId, String borrower, boolean returned) {

    static LoanResponse of(Loan loan) {
        return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
    }

}
