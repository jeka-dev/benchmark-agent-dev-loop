package com.example.library.book;

import com.example.library.NotFoundException;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
class BookController {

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
        return books.findAll(Sort.by("id")).stream().map(mapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    byte[] exportCsv() {
        return csv.write(books.findAll(Sort.by("id"))).getBytes(StandardCharsets.UTF_8);
    }

    /** The whole file is validated before anything is saved, and saveAll runs in one transaction. */
    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody byte[] body, @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        List<Book> imported = csv.read(body, contentType.getCharset()).stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList();
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }

    record ImportResponse(int imported) {
    }
}
