package com.example.library.book;

import jakarta.validation.Valid;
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

    private static final String TEXT_CSV = "text/csv";
    private static final String TEXT_CSV_UTF8 = "text/csv;charset=UTF-8";

    private final BookService service;
    private final BookCsv csv;

    public BookController(BookService service, BookCsv csv) {
        this.service = service;
        this.csv = csv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<BookResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public BookResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping(path = "/export", produces = TEXT_CSV_UTF8)
    public String exportCsv() {
        return csv.write(service.findAll());
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importCsv(@RequestBody String body) {
        return new ImportResponse(service.createAll(csv.read(body)));
    }
}
