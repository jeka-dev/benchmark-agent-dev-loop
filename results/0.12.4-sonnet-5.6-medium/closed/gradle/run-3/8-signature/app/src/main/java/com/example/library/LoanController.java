package com.example.library;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoanController {

    private final LibraryService library;
    private final LoanMapper loanMapper;

    public LoanController(LibraryService library, LoanMapper loanMapper) {
        this.library = library;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable Long id) {
        return loanMapper.toResponse(library.returnLoan(id));
    }
}
