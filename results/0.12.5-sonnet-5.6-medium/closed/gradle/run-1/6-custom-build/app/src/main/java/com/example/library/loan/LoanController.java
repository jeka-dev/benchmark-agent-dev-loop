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

    public record BorrowRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody BorrowRequest request) {
        return loanService.borrow(id, request.borrower());
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse giveBack(@PathVariable Long id) {
        return loanService.giveBack(id);
    }
}
