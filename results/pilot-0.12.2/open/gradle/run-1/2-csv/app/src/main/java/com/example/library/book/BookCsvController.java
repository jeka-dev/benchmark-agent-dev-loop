package com.example.library.book;

import com.example.library.error.BadRequestException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

    private static final MediaType CSV_UTF_8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BookService bookService;

    BookCsvController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping("/export")
    ResponseEntity<String> exportBooks() {
        return ResponseEntity.ok()
                .contentType(CSV_UTF_8)
                .body(BookCsv.write(bookService.findAll()));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] body,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType) {
        return bookService.importAll(BookCsv.read(decode(body, contentType.getCharset())));
    }

    /** Unlike a String body, defaults to UTF-8 and rejects invalid bytes instead of replacing them. */
    private static String decode(byte[] body, Charset declared) {
        Charset charset = declared != null ? declared : StandardCharsets.UTF_8;
        try {
            return charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset);
        }
    }
}
