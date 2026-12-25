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

    private final BookCsvService bookCsvService;

    public BookCsvController(BookCsvService bookCsvService) {
        this.bookCsvService = bookCsvService;
    }

    @GetMapping("/export")
    public ResponseEntity<String> exportBooks() {
        return ResponseEntity.ok().contentType(CSV_UTF_8).body(bookCsvService.exportBooks());
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody String csv) {
        return bookCsvService.importBooks(csv);
    }
}
