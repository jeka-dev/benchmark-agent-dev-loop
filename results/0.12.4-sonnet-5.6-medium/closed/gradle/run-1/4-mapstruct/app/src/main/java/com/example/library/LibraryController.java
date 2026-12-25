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

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    private static final String TEXT_CSV = "text/csv";

    private final LibraryService library;
    private final BookCsv csv;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookCsv csv, BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.csv = csv;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @GetMapping(path = "/books/export", produces = TEXT_CSV + ";charset=UTF-8")
    byte[] exportBooks() {
        return csv.write(library.listBooks());
    }

    @PostMapping(path = "/books/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] body) {
        return new ImportResponse(library.addBooks(csv.read(body)));
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookDto createBook(@Valid @RequestBody BookRequest request) {
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping("/books/{id}")
    BookDto getBook(@PathVariable Long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return loanMapper.toDto(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable Long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }
}
