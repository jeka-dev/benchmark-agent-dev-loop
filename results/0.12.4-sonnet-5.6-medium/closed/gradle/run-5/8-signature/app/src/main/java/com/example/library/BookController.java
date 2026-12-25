package com.example.library;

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

    private static final String CSV_UTF_8 = "text/csv;charset=UTF-8";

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
    public BookDto create(@Valid @RequestBody(required = false) NewBook request) {
        requireBody(request);
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    public List<BookDto> list() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping(value = "/export", produces = CSV_UTF_8)
    public ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(CSV_UTF_8))
                .body(BookCsv.write(library.listBooks()));
    }

    @PostMapping(value = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResult importBooks(@RequestBody(required = false) byte[] csv) {
        return new ImportResult(library.addBooks(BookCsv.read(csv)));
    }

    @GetMapping("/{id}")
    public BookDto get(@PathVariable Long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanDto borrow(@PathVariable Long id, @Valid @RequestBody(required = false) NewLoan request) {
        requireBody(request);
        return loanMapper.toDto(library.borrow(id, request.borrower()));
    }

    /** An absent body is not validated by {@code @Valid}, although all of its values are missing. */
    private static void requireBody(Object body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The request body is missing");
        }
    }
}
