package com.example.library;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/loans")
class LoanController {

    private final LibraryService library;

    LoanController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/{id}/return")
    LoanResponse returnLoan(@PathVariable long id) {
        return LoanResponse.of(library.returnLoan(id));
    }

}
