package com.example.library.book;

import com.example.library.NotFoundException;
import jakarta.validation.Valid;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    private static final MediaType TEXT_CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookRepository books;
    private final BookMapper bookMapper;
    private final BookCsv bookCsv;

    BookController(BookRepository books, BookMapper bookMapper, BookCsv bookCsv) {
        this.books = books;
        this.bookMapper = bookMapper;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody CreateBookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    public List<BookResponse> list() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return books.findById(id)
                .map(bookMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv() {
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF_8)
                .body(bookCsv.write(books.findAll(Sort.by("id"))));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType, @RequestBody byte[] content) {
        Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
        // Everything is parsed and validated first, then saved in a single transaction.
        return new ImportResponse(books.saveAll(bookCsv.read(content, charset)).size());
    }
}
