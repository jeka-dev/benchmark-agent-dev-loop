package com.example.library.book;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
class BookCsvController {

    private final BookService service;
    private final BookCsv csv;

    BookCsvController(BookService service, BookCsv csv) {
        this.service = service;
        this.csv = csv;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportBooks() {
        return csv.write(service.findAll());
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] content, @RequestHeader HttpHeaders headers) {
        Charset charset = Optional.ofNullable(headers.getContentType())
                .map(MediaType::getCharset)
                .orElse(StandardCharsets.UTF_8);
        return new ImportResponse(service.createAll(csv.read(content, charset)));
    }
}
