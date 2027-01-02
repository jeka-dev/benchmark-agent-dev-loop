package library;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    // Size limits match the default column length, so that too long values give a 400 rather than a 500
    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    record ImportResponse(int imported) {
    }

    private static final String TEXT_CSV = "text/csv";

    private final LibraryService library;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final GenreMapper genreMapper;

    public LibraryController(LibraryService library, BookMapper bookMapper, LoanMapper loanMapper,
            GenreMapper genreMapper) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.genreMapper = genreMapper;
    }

    // A missing or blank value gives a 422, other invalid values a 400. sendError keeps the default error body
    @ExceptionHandler
    void handleInvalidRequest(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missing = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        response.sendError((missing ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST).value());
    }

    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return genreMapper.toDtos(List.of(Genre.values()));
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    BookDto addBook(@Valid @RequestBody BookRequest request) {
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping("/books/export")
    ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8));
    }

    // The body is read as bytes: the charset is UTF-8 unless the request declares another one
    @PostMapping(path = "/books/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] body, @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType type) {
        Charset charset = Objects.requireNonNullElse(type.getCharset(), StandardCharsets.UTF_8);
        return new ImportResponse(library.addBooks(BookCsv.read(body, charset)));
    }

    @GetMapping("/books/{id}")
    BookDto getBook(@PathVariable Long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanDto borrow(@PathVariable Long id, @Valid @RequestBody LoanRequest request) {
        return loanMapper.toDto(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanDto returnLoan(@PathVariable Long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }
}
