package com.example.library;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record BookResponse(Long id, String title, String author, boolean available) {

        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {

        static LoanResponse of(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    record ImportResponse(int imported) {
    }

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;

    public LibraryController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse addBook(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        byte[] csv = BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(CSV_UTF8).body(csv);
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody(required = false) byte[] csv) {
        List<BookCsv.Row> rows = BookCsv.read(csv == null ? new byte[0] : csv);
        return new ImportResponse(library.addBooks(rows));
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable Long id) {
        return BookResponse.of(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return LoanResponse.of(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable Long id) {
        return LoanResponse.of(library.returnLoan(id));
    }
}
