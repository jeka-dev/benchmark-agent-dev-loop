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

    private static final String CSV = "text/csv";
    private static final String CSV_UTF_8 = "text/csv;charset=UTF-8";

    private final BookRepository books;
    private final BookCsv bookCsv;

    BookController(BookRepository books, BookCsv bookCsv) {
        this.books = books;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    List<BookResponse> list() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::of).toList();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return books.findById(id)
                .map(BookResponse::of)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @GetMapping(path = "/export", produces = CSV_UTF_8)
    String exportCsv() {
        return bookCsv.write(books.findAll(Sort.by("id")));
    }

    @PostMapping(path = "/import", consumes = CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody String csv) {
        // saveAll is transactional: either all the books are created, or none
        return new ImportResponse(books.saveAll(bookCsv.read(csv)).size());
    }
}
