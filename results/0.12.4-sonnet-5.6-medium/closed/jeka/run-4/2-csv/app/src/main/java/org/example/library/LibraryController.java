package org.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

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
            // Reading the id of a lazy association does not load it
            return new LoanView(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    record ImportResult(int imported) {
    }

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;

    public LibraryController(LibraryService library) {
        this.library = library;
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
        String csv = BookCsv.write(library.listBooks());
        return ResponseEntity.ok().contentType(CSV_UTF8).body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResult importBooks(@RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType,
                             @RequestBody byte[] body) {
        return new ImportResult(library.addBooks(BookCsv.read(body, contentType.getCharset())));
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
