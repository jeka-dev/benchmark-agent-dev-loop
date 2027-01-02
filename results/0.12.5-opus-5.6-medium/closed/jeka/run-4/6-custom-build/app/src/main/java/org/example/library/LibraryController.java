package org.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    // Sizes match the default length of the database columns
    public record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    public record LoanRequest(@NotBlank @Size(max = 255) String borrower) {
    }

    public record ImportResponse(int imported) {
    }

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryController(LibraryService library, BookMapper bookMapper, LoanMapper loanMapper) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookDto createBook(@Valid @RequestBody BookRequest request) {
        return bookMapper.toDto(library.createBook(request.title(), request.author()));
    }

    @GetMapping("/books")
    public List<BookDto> listBooks() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping("/books/export")
    public ResponseEntity<byte[]> exportBooks() {
        byte[] csv = BookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(TEXT_CSV).body(csv);
    }

    // The body is read as bytes because Spring decodes text as ISO-8859-1 when the request sets no charset
    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody byte[] csv,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
        return new ImportResponse(library.importBooks(BookCsv.read(csv, charset)));
    }

    @GetMapping("/books/{id}")
    public BookDto getBook(@PathVariable long id) {
        return bookMapper.toDto(library.getBook(id));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanDto borrowBook(@PathVariable long id, @Valid @RequestBody LoanRequest request) {
        return loanMapper.toDto(library.borrowBook(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    public LoanDto returnLoan(@PathVariable long id) {
        return loanMapper.toDto(library.returnLoan(id));
    }
}
