package com.example.library.book;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookCsvController {

    private final BookCsvService csvService;

    public BookCsvController(BookCsvService csvService) {
        this.csvService = csvService;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public String exportBooks() {
        return csvService.exportBooks();
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody String csv) {
        return new ImportResponse(csvService.importBooks(csv));
    }
}
