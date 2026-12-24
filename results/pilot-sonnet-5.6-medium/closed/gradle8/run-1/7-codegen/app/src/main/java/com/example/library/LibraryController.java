package com.example.library;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;
    private final BookCsv csv;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookCsv csv, BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.csv = csv;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    /** A missing or blank value is 422; any other invalid value, such as an overlong one, is 400. */
    @ExceptionHandler
    void invalidRequest(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        response.sendError((blank ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.BAD_REQUEST).value());
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookDto addBook(@Valid @RequestBody NewBook request) {
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok().contentType(CSV).body(csv.write(bookMapper.toDtos(library.listBooks())));
    }

    @PostMapping(value = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody(required = false) byte[] body) {
        List<Book> books = csv.read(body == null ? new byte[0] : body);
        return new ImportResponse(library.addBooks(books));
    }

    @GetMapping("/books/{id}")
    BookDto getBook(@PathVariable Long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable Long id, @Valid @RequestBody NewLoan request) {
        return loanMapper.toDto(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable Long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }
}
