package com.example.library.loan;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping("/books/{bookId}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrowBook(@PathVariable Long bookId, @Valid @RequestBody CreateLoanRequest request) {
        return loanService.borrowBook(bookId, request.borrower());
    }

    @PostMapping("/loans/{loanId}/return")
    public LoanResponse returnLoan(@PathVariable Long loanId) {
        return loanService.returnLoan(loanId);
    }
}
