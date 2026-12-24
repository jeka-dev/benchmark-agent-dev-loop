package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestController
public class LibraryController {

    private final LibraryService library;

    /**
     * Borrowing checks the book and the borrower's loan count before writing, so only one loan is
     * made at a time. The lock is taken outside the transaction, which has therefore committed when
     * the lock is released. This is enough because the in-memory database belongs to one process.
     */
    private final Object borrowLock = new Object();

    public LibraryController(LibraryService library) {
        this.library = library;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@NotNull @Valid @RequestBody(required = false) CreateBookRequest request) {
        return library.createBook(request);
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping(path = "/books/export", produces = "text/csv;charset=UTF-8")
    public byte[] exportBooks() {
        return BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(
            @RequestBody(required = false) byte[] body, @RequestHeader HttpHeaders headers) {
        Charset charset = headers.getContentType().getCharset();
        List<CreateBookRequest> books = BookCsv.read(
                body != null ? body : new byte[0], charset != null ? charset : StandardCharsets.UTF_8);
        return new ImportResponse(library.importBooks(books));
    }

    @GetMapping("/books/{id}")
    public BookResponse getBook(@PathVariable Long id) {
        return library.getBook(id);
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrowBook(
            @PathVariable Long id, @NotNull @Valid @RequestBody(required = false) BorrowRequest request) {
        synchronized (borrowLock) {
            return library.borrowBook(id, request);
        }
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable Long id) {
        return library.returnLoan(id);
    }

    /** A missing body or a missing or blank value is 422. Unreadable JSON remains 400. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public void handleInvalidValues(HttpServletResponse response) throws IOException {
        response.sendError(HttpStatus.UNPROCESSABLE_CONTENT.value());
    }
}
