package com.example.library;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/loans")
class LoanController {

    private final LibraryService library;

    private final LoanMapper loanMapper;

    LoanController(LibraryService library, LoanMapper loanMapper) {
        this.library = library;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/{id}/return")
    LoanDto returnLoan(@PathVariable long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }

}
