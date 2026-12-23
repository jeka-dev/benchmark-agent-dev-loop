package library;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class LibraryController {

    private static final String CSV = "text/csv";

    private static final String CSV_UTF_8 = CSV + ";charset=UTF-8";

    private final LibraryService library;

    private final BookCsv bookCsv;

    LibraryController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return library.createBook(request.title(), request.author());
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return library.listBooks();
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable long id) {
        return library.getBook(id);
    }

    @GetMapping(path = "/books/export", produces = CSV_UTF_8)
    String exportBooks() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/books/import", consumes = CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody String csv) {
        List<BookRequest> books = bookCsv.read(csv);
        library.createBooks(books);
        return new ImportResponse(books.size());
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return library.borrowBook(id, request.borrower());
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable long id) {
        return library.returnLoan(id);
    }

}
