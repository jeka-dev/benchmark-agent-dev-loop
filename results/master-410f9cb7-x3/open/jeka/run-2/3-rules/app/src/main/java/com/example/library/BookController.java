package com.example.library;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
class BookController {

    private static final String CSV = "text/csv";

    private static final String CSV_UTF_8 = "text/csv;charset=UTF-8";

    private final LibraryService library;

    private final BookCsv bookCsv;

    BookController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookResponse> list() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return BookResponse.of(library.getBook(id));
    }

    @GetMapping(path = "/export", produces = CSV_UTF_8)
    String exportCsv() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/import", consumes = CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody String csv) {
        return new ImportResponse(library.addBooks(bookCsv.read(csv)));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return LoanResponse.of(library.borrowBook(id, request.borrower()));
    }

    // 255 is the length of the database columns
    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    record BookResponse(Long id, String title, String author, boolean available) {

        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }

    }

}
