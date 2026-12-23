package com.example.library.loan;

public record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {

    static LoanResponse of(Loan loan) {
        return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
    }

}
