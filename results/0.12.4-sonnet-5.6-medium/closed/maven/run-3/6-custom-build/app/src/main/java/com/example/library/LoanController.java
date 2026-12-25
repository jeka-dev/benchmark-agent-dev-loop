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

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    private final LibraryService library;
    private final LoanMapper mapper;

    public LoanController(LibraryService library, LoanMapper mapper) {
        this.library = library;
        this.mapper = mapper;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable Long id, @Valid @RequestBody NewLoan request) {
        return mapper.toDto(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto giveBack(@PathVariable Long id) {
        return mapper.toDto(library.returnLoan(id));
    }
}
