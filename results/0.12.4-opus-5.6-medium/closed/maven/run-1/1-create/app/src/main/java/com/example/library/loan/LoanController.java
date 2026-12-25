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

    private final LoanService service;

    LoanController(LoanService service) {
        this.service = service;
    }

    @PostMapping("/books/{bookId}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrowBook(@PathVariable Long bookId, @Valid @RequestBody LoanRequest request) {
        return service.borrowBook(bookId, request);
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnBook(@PathVariable Long id) {
        return service.returnBook(id);
    }
}
