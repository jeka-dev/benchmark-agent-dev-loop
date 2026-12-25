package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record BookResponse(Long id, String title, String author, boolean available) {
        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    record LoanResponse(Long id, Long bookId, String borrower, boolean returned) {
        static LoanResponse of(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    record ImportResponse(int imported) {
    }

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;
    private final Validator validator;

    public LibraryController(LibraryService library, Validator validator) {
        this.library = library;
        this.validator = validator;
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        byte[] csv = BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(CSV_UTF8).body(csv);
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestHeader HttpHeaders headers, @RequestBody byte[] body) {
        Charset charset = headers.getContentType().getCharset();
        List<BookRequest> requests = BookCsv.read(body, charset != null ? charset : StandardCharsets.UTF_8);
        // Check every line before saving any, with the same rules as POST /books.
        // A blank value on any line takes precedence over other invalid values.
        var violations = requests.stream().flatMap(r -> validator.validate(r).stream()).toList();
        if (!violations.isEmpty()) {
            boolean blank = violations.stream()
                    .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
            throw new ResponseStatusException(blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST);
        }
        List<Book> books = requests.stream().map(r -> new Book(r.title(), r.author())).toList();
        return new ImportResponse(library.addBooks(books));
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse addBook(@Valid @RequestBody(required = false) BookRequest request) {
        requireBody(request);
        return BookResponse.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable Long id) {
        return BookResponse.of(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody(required = false) LoanRequest request) {
        requireBody(request);
        return LoanResponse.of(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable Long id) {
        return LoanResponse.of(library.returnLoan(id));
    }

    /** Answers 422 if a value is missing or blank, and 400 for any other invalid value. */
    @ExceptionHandler
    void handleInvalidRequest(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        response.sendError((blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST).value());
    }

    /** Without a body, all the values are missing. */
    private static void requireBody(Object request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }
}
