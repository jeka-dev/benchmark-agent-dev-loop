package com.example.library;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    private static final MediaType CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;
    private final BookCsv csv;

    public LibraryController(LibraryService library, BookCsv csv) {
        this.library = library;
        this.csv = csv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return library.createBook(request);
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/export")
    public ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok().contentType(CSV_UTF_8).body(csv.write(library.listBooks()));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(HttpEntity<byte[]> request) {
        MediaType contentType = request.getHeaders().getContentType();
        List<BookRequest> books = csv.read(request.getBody(), contentType == null ? null : contentType.getCharset());
        return new ImportResponse(library.importBooks(books));
    }

    @GetMapping("/books/{id}")
    public BookResponse getBook(@PathVariable Long id) {
        return library.getBook(id);
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrowBook(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request);
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable Long id) {
        return library.returnLoan(id);
    }
}
