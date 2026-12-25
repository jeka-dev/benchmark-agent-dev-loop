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

    private final LoanService loanService;

    private final LoanMapper mapper;

    LoanController(LoanService loanService, LoanMapper mapper) {
        this.loanService = loanService;
        this.mapper = mapper;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    // synchronized: the loan limit is a count followed by an insert, and simultaneous requests for
    // different books would otherwise all pass the count. The lock is held until the service's
    // transaction has committed. It only covers one application instance, as does the in-memory database.
    synchronized LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody BorrowRequest request) {
        return mapper.toResponse(loanService.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse giveBack(@PathVariable Long id) {
        return mapper.toResponse(loanService.giveBack(id));
    }
}
