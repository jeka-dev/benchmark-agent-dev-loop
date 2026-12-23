package com.example.library;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
class BookController {

    private final LibraryService library;

    BookController(LibraryService library) {
        this.library = library;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return library.addBook(request.title(), request.author());
    }

    @GetMapping
    List<BookResponse> list() {
        return library.listBooks();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return library.getBook(id);
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request.borrower());
    }

}
