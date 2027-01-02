package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    // 255 is the default column length: longer values are rejected with 400 rather than failing in the database
    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    record BookView(Long id, String title, String author, boolean available) {

        static BookView of(Book book) {
            return new BookView(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    record LoanView(Long id, Long bookId, String borrower, boolean returned) {

        static LoanView of(Loan loan) {
            return new LoanView(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    record ImportResult(int imported) {
    }

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;

    public LibraryController(LibraryService library) {
        this.library = library;
    }

    // A missing or blank value gets 422, any other invalid value 400
    @ExceptionHandler
    void invalidRequest(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        response.sendError((blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST).value());
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookView addBook(@Valid @RequestBody NewBook request) {
        return BookView.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookView> books() {
        return library.findBooks().stream().map(BookView::of).toList();
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        byte[] csv = BookCsv.write(library.findBooks()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(TEXT_CSV).body(csv);
    }

    // The body is read as bytes: Spring would decode text/* without a charset as ISO-8859-1 rather than UTF-8
    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResult importBooks(@RequestBody byte[] body, @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = Objects.requireNonNullElse(contentType.getCharset(), StandardCharsets.UTF_8);
        return new ImportResult(library.importBooks(BookCsv.read(new String(body, charset))));
    }

    @GetMapping("/books/{id}")
    BookView book(@PathVariable Long id) {
        return BookView.of(library.findBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanView borrow(@PathVariable Long id, @Valid @RequestBody NewLoan request) {
        return LoanView.of(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanView returnLoan(@PathVariable Long id) {
        return LoanView.of(library.returnLoan(id));
    }
}
