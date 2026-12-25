package org.example.library.loan;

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

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {

        static LoanResponse of(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    private final LoanService loanService;

    LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return LoanResponse.of(loanService.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable Long id) {
        return LoanResponse.of(loanService.returnLoan(id));
    }
}
