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

    record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
        static LoanResponse from(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    private final LibraryService library;

    public LoanController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody NewLoan request) {
        return LoanResponse.from(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse giveBack(@PathVariable Long id) {
        return LoanResponse.from(library.returnLoan(id));
    }
}
