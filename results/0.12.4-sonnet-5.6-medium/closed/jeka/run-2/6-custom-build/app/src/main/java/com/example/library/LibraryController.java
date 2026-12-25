package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LibraryController {

    // 255 is the length of the database columns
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
    BookResponse addBook(@Valid @RequestBody(required = false) BookRequest request) {
        requireBody(request);
        return bookMapper.toResponse(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return bookMapper.toResponses(library.listBooks());
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok()
                .header("Content-Type", "text/csv;charset=UTF-8")
                .body(BookCsv.write(bookMapper.toResponses(library.listBooks())));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody(required = false) byte[] content) {
        return new ImportResponse(library.addBooks(BookCsv.read(requireBody(content))));
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable long id) {
        return bookMapper.toResponse(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable long id, @Valid @RequestBody(required = false) LoanRequest request) {
        requireBody(request);
        return loanMapper.toResponse(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable long id) {
        return loanMapper.toResponse(library.returnLoan(id));
    }

    private static <T> T requireBody(T body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Missing request body");
        }
        return body;
    }
}
