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

@RestController
class LibraryController {

    private static final String TEXT_CSV = "text/csv";

    private static final String TEXT_CSV_UTF8 = "text/csv;charset=UTF-8";

    private final LibraryService library;

    private final BookCsv bookCsv;

    LibraryController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookDto addBook(@Valid @RequestBody BookRequest request) {
        return library.addBook(request);
    }

    @GetMapping("/books")
    List<BookDto> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/{id}")
    BookDto getBook(@PathVariable long id) {
        return library.getBook(id);
    }

    @GetMapping(path = "/books/export", produces = TEXT_CSV_UTF8)
    String exportBooks() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/books/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody String csv) {
        return new ImportResponse(library.addBooks(bookCsv.read(csv)).size());
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request.borrower());
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable long id) {
        return library.returnLoan(id);
    }

    // 255 is the length of the database column
    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

}
