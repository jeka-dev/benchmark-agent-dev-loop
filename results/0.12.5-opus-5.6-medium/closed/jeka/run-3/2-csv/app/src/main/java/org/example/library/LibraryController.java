package org.example.library;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    private static final String CSV = "text/csv";

    private final LibraryService library;
    private final BookCsv bookCsv;

    public LibraryController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return library.createBook(request);
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/{id}")
    public BookResponse getBook(@PathVariable long id) {
        return library.getBook(id);
    }

    @GetMapping(path = "/books/export", produces = CSV + ";charset=UTF-8")
    public String exportBooks() {
        return bookCsv.write(library.listBooks());
    }

    /** The body is read as bytes: as a string, it would be decoded as ISO-8859-1 when no charset is specified. */
    @PostMapping(path = "/books/import", consumes = CSV)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody byte[] body,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = Objects.requireNonNullElse(contentType.getCharset(), StandardCharsets.UTF_8);
        return new ImportResponse(library.createBooks(bookCsv.read(body, charset)));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request);
    }

    @PostMapping("/loans/{id}/return")
    public LoanResponse returnLoan(@PathVariable long id) {
        return library.returnLoan(id);
    }
}
