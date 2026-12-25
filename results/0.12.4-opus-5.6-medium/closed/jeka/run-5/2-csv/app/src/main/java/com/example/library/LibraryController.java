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

    // The size limits match the default length of the database columns
    public record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    public record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    public record BookResponse(long id, String title, String author, boolean available) {

        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    public record LoanResponse(long id, long bookId, String borrower, boolean returned) {

        static LoanResponse of(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    private final LibraryService library;

    public LibraryController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(library.createBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/books/{id}")
    public BookResponse getBook(@PathVariable long id) {
        return BookResponse.of(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return LoanResponse.of(library.borrowBook(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable long id) {
        return LoanResponse.of(library.returnLoan(id));
    }
}
