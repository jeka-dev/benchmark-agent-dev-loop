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

    record ImportResponse(int imported) {
    }

    private static final String CSV_UTF8 = "text/csv;charset=UTF-8";

    private final LibraryService library;
    private final BookCsv csv;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookCsv csv,
                             BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.csv = csv;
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

    // No body at all means that every value is missing.
    private static void requireBody(Object body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Request body is missing");
        }
    }
}
