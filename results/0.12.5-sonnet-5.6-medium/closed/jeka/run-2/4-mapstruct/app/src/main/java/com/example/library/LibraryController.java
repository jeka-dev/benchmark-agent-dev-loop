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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LibraryController {

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    private final LibraryService library;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookDto addBook(@Valid @RequestBody(required = false) BookRequest request) {
        requireBody(request);
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping(path = "/books/export", produces = "text/csv;charset=UTF-8")
    byte[] exportBooks() {
        return BookCsv.write(bookMapper.toDtos(library.listBooks()));
    }

    // The body is read as bytes: as a String, it would be decoded as ISO-8859-1 when no charset is given
    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody(required = false) byte[] csv) {
        return new ImportResponse(library.importBooks(BookCsv.read(csv)));
    }

    @GetMapping("/books/{id}")
    BookDto getBook(@PathVariable Long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable Long id, @Valid @RequestBody(required = false) LoanRequest request) {
        requireBody(request);
        return loanMapper.toDto(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable Long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }

    private static void requireBody(Object body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Empty body");
        }
    }
}
