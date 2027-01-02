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
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/books")
public class BookController {

    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResult(int imported) {
    }

    private static final String TEXT_CSV = "text/csv";

    private final LibraryService library;

    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public BookController(LibraryService library, BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody(required = false) NewBook request) {
        requirePresent(request);
        return bookMapper.toResponse(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookResponse> list() {
        return bookMapper.toResponses(library.listBooks());
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.parseMediaType(TEXT_CSV), StandardCharsets.UTF_8))
                .body(BookCsv.write(library.listBooks()));
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResult importBooks(@RequestBody(required = false) byte[] csv) {
        requirePresent(csv);
        return new ImportResult(library.addBooks(BookCsv.read(csv)));
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable Long id) {
        return bookMapper.toResponse(library.getBook(id));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable Long id, @Valid @RequestBody(required = false) NewLoan request) {
        requirePresent(request);
        return loanMapper.toResponse(library.borrow(id, request.borrower()));
    }

    private static void requirePresent(Object body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Request body is missing");
        }
    }
}
