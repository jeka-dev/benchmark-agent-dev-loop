package com.example.library;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoanController {

    private final LibraryService library;

    public LoanController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/loans/{id}/return")
    public Loan returnLoan(@PathVariable Long id) {
        return library.returnLoan(id);
    }
}
