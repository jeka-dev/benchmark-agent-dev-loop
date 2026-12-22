package com.example.library;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

    private static final MediaType CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;

    public BookController(LibraryService library) {
        this.library = library;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody CreateBookRequest request) {
        return library.createBook(request.title(), request.author());
    }

    @GetMapping
    public List<BookResponse> list() {
        return library.listBooks();
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return library.getBook(id);
    }

    @GetMapping("/export")
    public ResponseEntity<String> exportCsv() {
        return ResponseEntity.ok().contentType(CSV_UTF_8).body(BookCsv.write(library.listBooks()));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody String csv) {
        return new ImportResponse(library.importBooks(BookCsv.read(csv)));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody CreateLoanRequest request) {
        return library.borrowBook(id, request.borrower());
    }
}
