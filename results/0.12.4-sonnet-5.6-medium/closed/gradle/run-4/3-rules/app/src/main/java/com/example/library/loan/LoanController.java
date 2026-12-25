package com.example.library.loan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoanController {

    record BorrowRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {

        static LoanResponse from(Loan loan) {
            // Reading the id of a lazy association does not load the book.
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    private final LoanService loanService;

    LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    // synchronized: the loan limit is a count followed by an insert, and simultaneous requests for
    // different books would otherwise all pass the count. The lock is held until the service's
    // transaction has committed. It only covers one application instance, as does the in-memory database.
    synchronized LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody BorrowRequest request) {
        return LoanResponse.from(loanService.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse giveBack(@PathVariable Long id) {
        return LoanResponse.from(loanService.giveBack(id));
    }
}
