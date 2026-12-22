package com.example.library.book;

import com.example.library.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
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

    private static final Sort BY_ID = Sort.by("id");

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
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    List<BookResponse> list() {
        return bookMapper.toResponses(books.findAll(BY_ID));
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable("id") long id) {
        return books.findById(id)
                .map(bookMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportCsv() {
        return bookCsv.write(books.findAll(BY_ID));
    }

    /** All or nothing: every line is validated first, then the books are saved in a single transaction. */
    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody byte[] csv) {
        return new ImportResponse(books.saveAll(bookCsv.read(csv)).size());
    }

}
