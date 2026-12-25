package com.example.library;

import jakarta.validation.Valid;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    private static final String CSV_UTF_8 = "text/csv;charset=UTF-8";

    private final LibraryService library;
    private final BookCsv bookCsv;

    public BookController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return library.createBook(request);
    }

    @GetMapping
    public List<BookResponse> list() {
        return library.listBooks();
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return library.getBook(id);
    }

    @GetMapping(path = "/export", produces = CSV_UTF_8)
    public byte[] exportCsv() {
        return bookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping(path = "/import", consumes = "text/csv", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(
            @RequestBody byte[] csv, @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
        return new ImportResponse(library.createBooks(bookCsv.read(csv, charset)));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request);
    }
}
