package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LibraryController {

    // 255 is the default column length; longer values are rejected with 400.
    record BookRequest(@NotBlank @Size(max = 255) String title,
                       @NotBlank @Size(max = 255) String author) {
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
            // Reading the id of a lazy association does not load the book.
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    record ImportResponse(int imported) {
    }

    private static final String CSV_UTF8 = "text/csv;charset=UTF-8";

    private final LibraryService library;
    private final BookCsv csv;

    public LibraryController(LibraryService library, BookCsv csv) {
        this.library = library;
        this.csv = csv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse addBook(@Valid @RequestBody(required = false) BookRequest request) {
        requireBody(request);
        return BookResponse.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping(value = "/books/export", produces = CSV_UTF8)
    byte[] exportBooks() {
        return csv.write(library.listBooks());
    }

    @PostMapping(value = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody(required = false) byte[] body) {
        // The whole file is parsed and validated before anything is saved.
        return new ImportResponse(library.addBooks(csv.read(body == null ? new byte[0] : body)));
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable Long id) {
        return BookResponse.of(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody(required = false) LoanRequest request) {
        requireBody(request);
        return LoanResponse.of(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable Long id) {
        return LoanResponse.of(library.returnLoan(id));
    }

    // No body at all means that every value is missing.
    private static void requireBody(Object body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Request body is missing");
        }
    }
}
