package app;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
class LibraryController {

    // Sizes match the default length of the database columns
    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record BookResponse(long id, String title, String author, boolean available) {

        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }
    }

    record LoanResponse(long id, long bookId, String borrower, boolean returned) {

        static LoanResponse of(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBorrower(), loan.isReturned());
        }
    }

    record ImportResponse(int imported) {
    }

    private final LibraryService library;

    private final BookCsv bookCsv;

    LibraryController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(library.createBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookResponse> listBooks() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/books/{id}")
    BookResponse getBook(@PathVariable long id) {
        return BookResponse.of(library.getBook(id));
    }

    @GetMapping(path = "/books/export", produces = "text/csv;charset=UTF-8")
    String exportBooks() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] csv, @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = contentType.getCharset() == null ? StandardCharsets.UTF_8 : contentType.getCharset();
        List<Book> books = bookCsv.read(csv, charset).stream()
                .map(book -> new Book(book.title(), book.author()))
                .toList();
        return new ImportResponse(library.createBooks(books));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return LoanResponse.of(library.borrowBook(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse returnLoan(@PathVariable long id) {
        return LoanResponse.of(library.returnLoan(id));
    }

}
