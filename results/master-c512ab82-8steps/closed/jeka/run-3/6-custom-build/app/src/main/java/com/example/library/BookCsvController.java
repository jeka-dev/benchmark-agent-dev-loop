package com.example.library;

import com.example.library.BookController.BookRequest;
import com.example.library.BookCsv.InvalidCsvException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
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
    private final BookMapper bookMapper;
    private final Validator validator;

    public BookCsvController(LibraryService library, BookMapper bookMapper, Validator validator) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.validator = validator;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public String exportBooks() {
        return BookCsv.write(bookMapper.toResponses(library.listBooks()));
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
        validate(books);
        return new ImportResponse(library.importBooks(books));
    }

    /** Applies the rules of 'POST /books': 422 if any value is missing or blank, else 400 if another rule is broken. */
    private void validate(List<BookRequest> books) {
        String otherError = null;
        for (int i = 0; i < books.size(); i++) {
            for (var violation : validator.validate(books.get(i))) {
                String error = "Book " + (i + 1) + ": " + violation.getPropertyPath() + " " + violation.getMessage();
                if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, error);
                }
                otherError = otherError == null ? error : otherError;
            }
        }
        if (otherError != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, otherError);
        }
    }

    public record ImportResponse(int imported) {
    }
}
