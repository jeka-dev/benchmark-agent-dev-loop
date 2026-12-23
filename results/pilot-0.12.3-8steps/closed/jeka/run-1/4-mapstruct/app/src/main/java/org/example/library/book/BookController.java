package org.example.library.book;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;
import org.example.library.error.NotFoundException;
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
public class BookController {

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
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    public List<BookResponse> list() {
        return findAll().stream().map(mapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public byte[] exportCsv() {
        return csv.write(findAll()).getBytes(StandardCharsets.UTF_8);
    }

    /** Creates all the books of the CSV, or none if any line is invalid. */
    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody byte[] body,
                                    @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = contentType.getCharset() == null ? StandardCharsets.UTF_8 : contentType.getCharset();
        List<Book> imported = books.saveAll(csv.read(body, charset));
        return new ImportResponse(imported.size());
    }

    private List<Book> findAll() {
        return books.findAll(Sort.by("id"));
    }
}
