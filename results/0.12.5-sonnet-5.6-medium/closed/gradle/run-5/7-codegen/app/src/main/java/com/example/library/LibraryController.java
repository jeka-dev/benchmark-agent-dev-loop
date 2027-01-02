package com.example.library;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LibraryController {

    private final LibraryService library;
    private final BookCsv csv;

    public LibraryController(LibraryService library, BookCsv csv) {
        this.library = library;
        this.csv = csv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse addBook(@Valid @RequestBody(required = false) BookRequest request) {
        return library.addBook(required(request));
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/export")
    public ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.write(library.listBooks()));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody(required = false) byte[] body) {
        return new ImportResponse(library.addBooks(csv.read(body)));
    }

    @GetMapping("/books/{id}")
    public BookResponse getBook(@PathVariable Long id) {
        return library.getBook(id);
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody(required = false) LoanRequest request) {
        return library.borrow(id, required(request));
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable Long id) {
        return library.returnLoan(id);
    }

    /** No body at all (or a JSON null) means that every value is missing. */
    private static <T> T required(T body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The request body is missing");
        }
        return body;
    }
}
