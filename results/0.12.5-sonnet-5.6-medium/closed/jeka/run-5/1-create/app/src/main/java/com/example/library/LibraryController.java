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

@RestController
public class LibraryController {

    // 255 is the default column length: longer values are rejected with 400 rather than failing in the database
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
            return new LoanView(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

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
    List<BookView> books() {
        return library.findBooks().stream().map(BookView::of).toList();
    }

    @GetMapping("/books/{id}")
    BookView book(@PathVariable Long id) {
        return BookView.of(library.findBook(id));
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
