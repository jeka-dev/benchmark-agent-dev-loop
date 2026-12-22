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

    private final BookService service;
    private final BookCsv csv;

    public BookCsvController(BookService service, BookCsv csv) {
        this.service = service;
        this.csv = csv;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportBooks() {
        return csv.write(service.list());
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody String body) {
        return new ImportResponse(service.createAll(csv.read(body)));
    }
}
