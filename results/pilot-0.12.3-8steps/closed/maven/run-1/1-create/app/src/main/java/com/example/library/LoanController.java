package com.example.library;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/loans")
public class LoanController {

    private final LibraryService library;

    public LoanController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/{id}/return")
    public LoanResponse returnLoan(@PathVariable long id) {
        return LoanResponse.from(library.returnLoan(id));
    }
}
