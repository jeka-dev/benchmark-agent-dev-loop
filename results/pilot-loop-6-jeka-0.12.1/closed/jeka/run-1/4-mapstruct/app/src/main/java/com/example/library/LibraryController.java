package com.example.library;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    private final LibraryService library;

    private final BookCsv bookCsv;

    private final BookMapper bookMapper;

    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookCsv bookCsv, BookMapper bookMapper,
            LoanMapper loanMapper) {
        this.library = library;
        this.bookCsv = bookCsv;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookDto createBook(@Valid @RequestBody BookRequest request) {
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    public List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping("/books/{id}")
    public BookDto getBook(@PathVariable("id") long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    // No "produces" here: a request not accepting CSV would fall through to /books/{id}
    @GetMapping("/books/export")
    public ResponseEntity<String> exportBooks() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(bookCsv.write(bookMapper.toDtos(library.listBooks())));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody String csv) {
        return new ImportResponse(library.addBooks(bookCsv.read(csv)));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanDto borrowBook(@PathVariable("id") long id, @Valid @RequestBody LoanRequest request) {
        return loanMapper.toDto(library.borrowBook(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    public LoanDto returnLoan(@PathVariable("id") long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }

    // Max sizes match the default length of the database columns

    public record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    public record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    public record ImportResponse(int imported) {
    }

}
