package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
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

    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    record BookView(Long id, String title, String author, boolean available) {
        static BookView of(Book book) {
            return new BookView(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    record LoanView(Long id, Long bookId, String borrower, boolean returned) {
        static LoanView of(Loan loan) {
            // getId() on the lazy book proxy does not need an open session
            return new LoanView(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    private final LibraryService library;
    private final BookCsv csv;

    LibraryController(LibraryService library, BookCsv csv) {
        this.library = library;
        this.csv = csv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookView addBook(@Valid @RequestBody NewBook request) {
        return BookView.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookView> listBooks() {
        return library.listBooks().stream().map(BookView::of).toList();
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Integer> importBooks(@RequestBody String body) {
        return Map.of("imported", library.addBooks(csv.read(body)));
    }

    @GetMapping("/books/{id}")
    BookView getBook(@PathVariable Long id) {
        return BookView.of(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanView borrow(@PathVariable Long id, @Valid @RequestBody NewLoan request) {
        return LoanView.of(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanView returnLoan(@PathVariable Long id) {
        return LoanView.of(library.returnLoan(id));
    }
}
