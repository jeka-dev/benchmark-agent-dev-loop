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
class LoanController {

    private final LibraryService library;

    private final LoanMapper mapper;

    LoanController(LibraryService library, LoanMapper mapper) {
        this.library = library;
        this.mapper = mapper;
    }

    @PostMapping("/books/{bookId}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable long bookId, @Valid @RequestBody BorrowRequest request) {
        return mapper.toDto(library.borrowBook(bookId, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable long id) {
        return mapper.toDto(library.returnLoan(id));
    }

    record BorrowRequest(@NotBlank @Size(max = 255) String borrower) {
    }

}
