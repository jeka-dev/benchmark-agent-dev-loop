package org.example.library.book;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/books")
class BookCsvController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    record ImportResponse(int imported) {
    }

    private final BookRepository books;

    BookCsvController(BookRepository books) {
        this.books = books;
    }

    @GetMapping("/export")
    ResponseEntity<String> exportBooks() {
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .body(BookCsv.write(books.findAll(Sort.by("id"))));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody String csv) {
        // The whole file is validated before anything is saved, and saveAll runs in one transaction
        List<Book> imported = BookCsv.read(csv);
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }
}
