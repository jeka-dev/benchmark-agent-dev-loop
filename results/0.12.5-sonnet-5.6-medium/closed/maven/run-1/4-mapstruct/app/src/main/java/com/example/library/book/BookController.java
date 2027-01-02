package com.example.library.book;

import com.example.library.error.NotFoundException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    private final BookRepository books;

    private final BookCsv csv;

    private final BookMapper mapper;

    public BookController(BookRepository books, BookCsv csv, BookMapper mapper) {
        this.books = books;
        this.csv = csv;
        this.mapper = mapper;
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public byte[] exportCsv() {
        return csv.write(books.findAll(Sort.by("id")));
    }

    @PostMapping(value = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody byte[] body) {
        // read() validates every line first, and saveAll() runs in a single transaction
        return new ImportResponse(books.saveAll(csv.read(body)).size());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    public List<BookResponse> list() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
