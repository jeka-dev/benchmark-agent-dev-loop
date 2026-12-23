package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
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

    // The size limits match the default column length.
    public record CreateBookRequest(
            @NotBlank @Size(max = 255) String title,
            @NotBlank @Size(max = 255) String author) {
    }

    public record BorrowRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    public record ImportResponse(int imported) {
    }

    private static final String CSV = "text/csv";
    private static final String CSV_UTF_8 = CSV + ";charset=UTF-8";

    private final LibraryService library;
    private final BookCsv bookCsv;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public BookController(
            LibraryService library, BookCsv bookCsv, BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.bookCsv = bookCsv;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody CreateBookRequest request) {
        return bookMapper.toResponse(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    public List<BookResponse> list() {
        return bookMapper.toResponses(library.listBooks());
    }

    @GetMapping(path = "/export", produces = CSV_UTF_8)
    public String exportCsv() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/import", consumes = CSV)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody String csv) {
        List<Book> books = bookCsv.read(csv);
        library.addBooks(books);
        return new ImportResponse(books.size());
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable long id) {
        return bookMapper.toResponse(library.getBook(id));
    }

    @PostMapping("/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@PathVariable long id, @Valid @RequestBody BorrowRequest request) {
        return loanMapper.toResponse(library.borrowBook(id, request.borrower()));
    }
}
