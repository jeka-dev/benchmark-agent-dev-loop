package com.example.library.book;

import com.example.library.NotFoundException;
import jakarta.validation.Valid;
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

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/books")
class BookController {

    private static final String TEXT_CSV = "text/csv";
    private static final MediaType TEXT_CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookRepository books;
    private final BookMapper mapper;
    private final BookCsv csv;

    BookController(BookRepository books, BookMapper mapper, BookCsv csv) {
        this.books = books;
        this.mapper = mapper;
        this.csv = csv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    List<BookResponse> list() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    // No 'produces' here: a request not accepting text/csv would fall through to /books/{id}
    @GetMapping("/export")
    ResponseEntity<String> exportCsv() {
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF_8)
                .body(csv.write(books.findAll(Sort.by("id"))));
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody byte[] content,
                             @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
        // Everything is validated before saving, and saveAll runs in one transaction: all the books or none
        return new ImportResponse(books.saveAll(csv.read(content, charset)).size());
    }

}
