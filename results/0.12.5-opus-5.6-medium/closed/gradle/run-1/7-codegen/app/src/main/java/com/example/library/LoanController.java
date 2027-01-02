package com.example.library;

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

    record CreateLoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    private final LibraryService library;
    private final LoanMapper loanMapper;

    public LoanController(LibraryService library, LoanMapper loanMapper) {
        this.library = library;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/books/{bookId}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable Long bookId, @Valid @RequestBody CreateLoanRequest request) {
        return loanMapper.toDto(library.borrowBook(bookId, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable Long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }
}
