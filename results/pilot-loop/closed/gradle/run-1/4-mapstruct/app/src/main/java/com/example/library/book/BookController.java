package com.example.library.book;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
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

@RestController
@RequestMapping("/books")
class BookController {

    private static final String TEXT_CSV = "text/csv";
    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookService service;

    BookController(BookService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return service.create(request);
    }

    @GetMapping
    List<BookResponse> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping(path = "/export", produces = TEXT_CSV)
    ResponseEntity<byte[]> exportCsv() {
        return ResponseEntity.ok().contentType(TEXT_CSV_UTF8).body(service.exportCsv());
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody byte[] csv) {
        return service.importCsv(csv);
    }
}
