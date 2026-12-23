package library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/books")
class BookController {

    private static final String TEXT_CSV = "text/csv";

    private final LibraryService library;

    private final BookCsv bookCsv;

    BookController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookResponse> list() {
        return library.listBooks().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return BookResponse.of(library.getBook(id));
    }

    @GetMapping(path = "/export", produces = TEXT_CSV + ";charset=UTF-8")
    String exportCsv() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody String csv) {
        List<Book> books = bookCsv.read(csv).stream()
                .map(book -> new Book(book.title(), book.author()))
                .toList();
        library.addBooks(books);
        return new ImportResponse(books.size());
    }

    // Sizes match the default length of the database columns
    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record ImportResponse(int imported) {
    }

    record BookResponse(long id, String title, String author, boolean available) {

        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
        }

    }

}
