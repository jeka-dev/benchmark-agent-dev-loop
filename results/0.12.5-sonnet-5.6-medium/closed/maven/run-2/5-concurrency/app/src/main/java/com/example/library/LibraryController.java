package com.example.library;

import jakarta.validation.Valid;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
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
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LibraryController {

    private final LibraryService library;
    private final BookCsv csv;

    public LibraryController(LibraryService library, BookCsv csv) {
        this.library = library;
        this.csv = csv;
    }

    // Bodies are optional to Spring so that an absent one is reported as missing values (422), not as a 400.

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse addBook(@Valid @RequestBody(required = false) BookRequest request) {
        return library.addBook(requireBody(request));
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/export")
    public ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8));
    }

    /** The body is read as UTF-8 unless the Content-Type names another charset. */
    @PostMapping(value = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType,
            @RequestBody(required = false) byte[] body) {
        Charset charset = Objects.requireNonNullElse(contentType.getCharset(), StandardCharsets.UTF_8);
        byte[] document = Objects.requireNonNullElse(body, new byte[0]);
        return new ImportResponse(library.addBooks(csv.read(document, charset)));
    }

    @GetMapping("/books/{id}")
    public BookResponse getBook(@PathVariable Long id) {
        return library.getBook(id);
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody(required = false) LoanRequest request) {
        return library.borrow(id, requireBody(request));
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable Long id) {
        return library.returnLoan(id);
    }

    /** A missing or blank value gives 422; a request that is only invalid in other ways stays a 400. */
    @ExceptionHandler
    public ProblemDetail invalidRequest(MethodArgumentNotValidException e) {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        return ProblemDetail.forStatusAndDetail(
                blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST, "Invalid request content.");
    }

    private static <T> T requireBody(T body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The request body is missing");
        }
        return body;
    }
}
