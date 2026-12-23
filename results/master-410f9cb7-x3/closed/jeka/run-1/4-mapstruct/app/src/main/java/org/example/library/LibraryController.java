package org.example.library;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    private final LibraryService library;
    private final BookCsv bookCsv;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookCsv bookCsv, BookMapper bookMapper,
            LoanMapper loanMapper) {
        this.library = library;
        this.bookCsv = bookCsv;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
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
        return bookCsv.write(listBooks());
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody String csv) {
        List<Book> books = bookCsv.read(csv).stream()
                .map(book -> new Book(book.title(), book.author()))
                .toList();
        library.importBooks(books);
        return new ImportResponse(books.size());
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
