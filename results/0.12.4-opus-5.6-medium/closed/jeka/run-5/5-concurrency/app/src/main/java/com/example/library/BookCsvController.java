package com.example.library;

import com.example.library.LibraryController.BookRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BookCsvController {

    public record ImportResponse(int imported) {
    }

    private static final MediaType CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;
    private final BookMapper bookMapper;
    private final Validator validator;

    public BookCsvController(LibraryService library, BookMapper bookMapper, Validator validator) {
        this.library = library;
        this.bookMapper = bookMapper;
        this.validator = validator;
    }

    @GetMapping("/books/export")
    public ResponseEntity<byte[]> exportBooks() {
        String csv = BookCsv.write(bookMapper.toDtos(library.listBooks()));
        return ResponseEntity.ok().contentType(CSV_UTF_8).body(csv.getBytes(StandardCharsets.UTF_8));
    }

    // Takes bytes, as Spring would decode a String as ISO-8859-1 when the request has no charset
    @PostMapping(path = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(@RequestBody byte[] body,
            @RequestHeader("Content-Type") MediaType contentType) {
        List<Book> books = BookCsv.read(decode(body, contentType.getCharset()));
        // Same rules as POST /books
        List<ConstraintViolation<BookRequest>> violations = books.stream()
                .flatMap(book -> validator.validate(new BookRequest(book.getTitle(), book.getAuthor())).stream())
                .toList();
        if (violations.stream().anyMatch(BookCsvController::isMissingValue)) {
            throw new MissingValueException("Missing title or author: nothing imported");
        }
        if (!violations.isEmpty()) {
            throw new InvalidCsvException("Invalid title or author: nothing imported");
        }
        library.createBooks(books);
        return new ImportResponse(books.size());
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // Unlike new String(...), rejects the bytes that are invalid in the charset
            return (charset == null ? StandardCharsets.UTF_8 : charset).newDecoder()
                    .decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The body does not match its charset", e);
        }
    }
}
