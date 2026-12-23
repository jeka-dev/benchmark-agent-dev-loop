package com.example.library.book;

import com.example.library.error.BadRequestException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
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
public class BookCsvController {

    private final BookService bookService;
    private final BookCsv bookCsv;

    BookCsvController(BookService bookService, BookCsv bookCsv) {
        this.bookService = bookService;
        this.bookCsv = bookCsv;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public byte[] exportBooks() {
        return bookCsv.write(bookService.findAll()).getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType, @RequestBody byte[] body) {
        return new ImportResponse(bookService.createAll(bookCsv.read(decode(body, contentType.getCharset()))));
    }

    /** Decodes strictly: text in the wrong encoding is rejected rather than stored garbled. */
    private static String decode(byte[] body, Charset declared) {
        Charset charset = declared != null ? declared : StandardCharsets.UTF_8;
        try {
            return charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset + " text", e);
        }
    }
}
