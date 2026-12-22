package com.example.library.loan;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LoanController {

    private final LoanService loanService;

    LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable("id") long bookId, @Valid @RequestBody LoanRequest request) {
        return loanService.borrow(bookId, request.borrower());
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse giveBack(@PathVariable("id") long loanId) {
        return loanService.giveBack(loanId);
    }

}
