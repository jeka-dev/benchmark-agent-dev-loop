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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    record BookResponse(Long id, String title, String author, boolean available) {

        static BookResponse from(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    record ImportResult(int imported) {
    }

    private static final String TEXT_CSV = "text/csv";

    private final LibraryService library;

    public BookController(LibraryService library) {
        this.library = library;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody NewBook request) {
        return BookResponse.from(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookResponse> list() {
        return library.listBooks().stream().map(BookResponse::from).toList();
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.parseMediaType(TEXT_CSV), StandardCharsets.UTF_8))
                .body(BookCsv.write(library.listBooks()));
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResult importBooks(@RequestBody byte[] csv) {
        return new ImportResult(library.addBooks(BookCsv.read(csv)));
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable Long id) {
        return BookResponse.from(library.getBook(id));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody NewLoan request) {
        return LoanResponse.from(library.borrow(id, request.borrower()));
    }
}
