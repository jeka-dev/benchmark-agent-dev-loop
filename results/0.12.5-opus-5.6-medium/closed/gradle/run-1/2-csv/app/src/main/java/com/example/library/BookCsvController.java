package com.example.library;

import java.util.List;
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

    record ImportResponse(int imported) {
    }

    private final LibraryService library;

    public BookCsvController(LibraryService library) {
        this.library = library;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportBooks() {
        return BookCsv.write(library.listBooks());
    }

    // Read as bytes: as a String, a body without an explicit charset might not be decoded as UTF-8.
    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] content) {
        List<Book> books = BookCsv.read(content);
        library.addBooks(books);
        return new ImportResponse(books.size());
    }
}
