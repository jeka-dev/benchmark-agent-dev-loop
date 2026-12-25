package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@RestController
public class LibraryController {

    // Size limits match the default column length, so that overlong values get a 400 rather than a 500
    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResult(int imported) {
    }

    record GenreResponse(String code, String label, int shelf, Integer minAge) {
    }

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;

    public LibraryController(LibraryService library) {
        this.library = library;
    }

    /** A missing or blank value gets a 422, any other invalid value a 400. */
    @ExceptionHandler
    ProblemDetail invalidValues(MethodArgumentNotValidException e) {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        var status = blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        return ProblemDetail.forStatusAndDetail(status, "Invalid request content.");
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse addBook(@Valid @RequestBody NewBook book) {
        return library.addBook(book.title(), book.author());
    }

    @GetMapping("/genres")
    List<GenreResponse> listGenres() {
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(genre.name(), genre.label(), genre.shelf(), genre.minAge()))
                .toList();
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        byte[] csv = BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(CSV_UTF8).body(csv);
    }

    @PostMapping(value = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResult importBooks(@RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType,
                             @RequestBody byte[] content) {
        var charset = Objects.requireNonNullElse(contentType.getCharset(), StandardCharsets.UTF_8);
        return new ImportResult(library.importBooks(BookCsv.read(content, charset)));
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable Long id) {
        return library.getBook(id);
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody NewLoan loan) {
        return library.borrow(id, loan.borrower());
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable Long id) {
        return library.returnLoan(id);
    }
}
