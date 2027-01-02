package com.example.library.loan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoanController {

    record BorrowRequest(@NotBlank String borrower) {
    }

    private final LoanService loans;

    LoanController(LoanService loans) {
        this.loans = loans;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody BorrowRequest request) {
        return loans.borrow(id, request.borrower());
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse giveBack(@PathVariable Long id) {
        return loans.giveBack(id);
    }
}
