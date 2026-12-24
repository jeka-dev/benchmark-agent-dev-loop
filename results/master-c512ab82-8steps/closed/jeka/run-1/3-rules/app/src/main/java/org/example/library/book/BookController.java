package org.example.library.book;

import jakarta.validation.Valid;
import java.io.InputStream;
import java.util.List;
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

    private static final String CSV = "text/csv";
    private static final String CSV_UTF_8 = CSV + ";charset=UTF-8";

    private final BookService bookService;
    private final BookCsv bookCsv;

    BookController(BookService bookService, BookCsv bookCsv) {
        this.bookService = bookService;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return BookResponse.of(bookService.create(request.title(), request.author()));
    }

    @GetMapping
    List<BookResponse> list() {
        return bookService.list().stream().map(BookResponse::of).toList();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return BookResponse.of(bookService.get(id));
    }

    @GetMapping(path = "/export", produces = CSV_UTF_8)
    String exportCsv() {
        return bookCsv.write(bookService.list());
    }

    @PostMapping(path = "/import", consumes = CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(InputStream body) {
        List<BookRequest> books = bookCsv.read(body);
        bookService.createAll(books);
        return new ImportResponse(books.size());
    }
}
