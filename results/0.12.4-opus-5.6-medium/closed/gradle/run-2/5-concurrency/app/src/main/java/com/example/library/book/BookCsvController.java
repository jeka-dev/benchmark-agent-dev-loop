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
class BookCsvController {

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookCsvService csvService;

    BookCsvController(BookCsvService csvService) {
        this.csvService = csvService;
    }

    record ImportResponse(int imported) {
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> exportBooks() {
        return ResponseEntity.ok().contentType(TEXT_CSV).body(csvService.exportBooks());
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] body) {
        return new ImportResponse(csvService.importBooks(body));
    }
}
