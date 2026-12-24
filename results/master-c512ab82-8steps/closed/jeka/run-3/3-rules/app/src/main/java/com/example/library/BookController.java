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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    private final LibraryService library;

    public BookController(LibraryService library) {
        this.library = library;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    public List<BookResponse> list() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable long id) {
        return BookResponse.of(library.getBook(id));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return LoanResponse.of(library.borrowBook(id, request.borrower()));
    }

    // Sizes match the default length of the database columns

    public record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    public record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    public record BookResponse(long id, String title, String author, boolean available) {

        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }
}
