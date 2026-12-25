package com.example.library;

import jakarta.validation.Valid;
import java.util.List;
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
public class BookController {

    private final LibraryService library;
    private final BookCsv csv;

    public BookController(LibraryService library, BookCsv csv) {
        this.library = library;
        this.csv = csv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return library.createBook(request);
    }

    @GetMapping
    public List<BookResponse> list() {
        return library.listBooks();
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return library.getBook(id);
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public String exportCsv() {
        return csv.write(library.listBooks());
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody String body) {
        return new ImportResponse(library.createBooks(csv.read(body)));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request);
    }
}
