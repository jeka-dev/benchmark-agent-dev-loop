package com.example.library;

import com.example.library.BookController.BookRequest;
import com.example.library.BookCsv.InvalidCsvException;
import jakarta.validation.Validator;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/books")
public class BookCsvController {

    private final LibraryService library;
    private final Validator validator;

    public BookCsvController(LibraryService library, Validator validator) {
        this.library = library;
        this.validator = validator;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public String exportBooks() {
        return BookCsv.write(library.listBooks());
    }

    // The body is taken as bytes: Spring would decode a text without declared charset as ISO-8859-1
    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody byte[] body,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        Charset charset = contentType.getCharset() == null ? StandardCharsets.UTF_8 : contentType.getCharset();
        List<BookRequest> books;
        try {
            books = BookCsv.read(body, charset);
        } catch (InvalidCsvException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
        for (int i = 0; i < books.size(); i++) {
            validate(books.get(i), i + 1);
        }
        return new ImportResponse(library.importBooks(books));
    }

    /** Applies the rules of 'POST /books'. */
    private void validate(BookRequest book, int number) {
        validator.validate(book).stream().findFirst().ifPresent(violation -> {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Book " + number + ": " + violation.getPropertyPath() + " " + violation.getMessage());
        });
    }

    public record ImportResponse(int imported) {
    }
}
