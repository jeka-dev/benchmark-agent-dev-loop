package com.example.library.book;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/books")
public class BookController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookRepository books;
    private final BookCsv csv;
    private final BookMapper mapper;

    public BookController(BookRepository books, BookCsv csv, BookMapper mapper) {
        this.books = books;
        this.csv = csv;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<BookResponse> create(@Valid @RequestBody(required = false) CreateBookRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The request body is missing");
        }
        Book book = books.save(new Book(request.title(), request.author()));
        return ResponseEntity.created(URI.create("/books/" + book.getId())).body(mapper.toResponse(book));
    }

    @GetMapping
    public List<BookResponse> list() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = csv.write(books.findAll(Sort.by("id"))).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(TEXT_CSV_UTF8).body(body);
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody(required = false) byte[] body) {
        // Every line is validated before anything is saved, and saveAll runs in a single transaction.
        return new ImportResponse(books.saveAll(csv.read(body)).size());
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found: " + id));
    }
}
