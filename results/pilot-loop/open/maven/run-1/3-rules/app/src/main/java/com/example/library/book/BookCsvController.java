package com.example.library.book;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookCsvController {

    private static final MediaType CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookService bookService;
    private final BookCsv bookCsv;

    public BookCsvController(BookService bookService, BookCsv bookCsv) {
        this.bookService = bookService;
        this.bookCsv = bookCsv;
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok().contentType(CSV_UTF_8).body(bookCsv.write(bookService.findAll()));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody byte[] csv) {
        return new ImportResponse(bookService.createAll(bookCsv.read(csv)));
    }
}
