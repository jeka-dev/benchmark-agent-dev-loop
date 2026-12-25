package org.example.library;

import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.Reader;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    // Sizes match the default length of the database columns
    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    private final LibraryService library;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final Validator validator;

    LibraryController(LibraryService library, BookMapper bookMapper, LoanMapper loanMapper, Validator validator) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.validator = validator;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookDto createBook(@Valid @RequestBody BookRequest request) {
        return bookMapper.toDto(library.createBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping(path = "/books/export", produces = "text/csv;charset=UTF-8")
    String exportBooks() {
        return BookCsv.write(bookMapper.toDtos(library.listBooks()));
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(Reader csv) {
        List<Book> books = BookCsv.read(csv).stream().map(this::toValidBook).toList();
        library.createBooks(books);
        return new ImportResponse(books.size());
    }

    /** Applies the same rules as the creation of a single book. */
    private Book toValidBook(BookCsv.Line line) {
        if (line.title().isBlank() || line.author().isBlank()) {
            throw new MissingValueException("Line " + line.number() + ": blank title or author");
        }
        if (!validator.validate(new BookRequest(line.title(), line.author())).isEmpty()) {
            throw new InvalidCsvException("Line " + line.number() + ": invalid title or author");
        }
        return new Book(line.title(), line.author());
    }

    @GetMapping("/books/{id}")
    BookDto getBook(@PathVariable long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return loanMapper.toDto(library.borrowBook(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }
}
