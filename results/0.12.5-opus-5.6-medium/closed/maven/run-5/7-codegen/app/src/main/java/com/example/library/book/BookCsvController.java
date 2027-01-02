package com.example.library.book;

import com.example.library.BadRequestException;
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

    private final BookCsvService csvService;

    public BookCsvController(BookCsvService csvService) {
        this.csvService = csvService;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    public byte[] exportBooks() {
        return csvService.exportBooks().getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResponse importBooks(
            @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType, @RequestBody byte[] body) {
        Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
        return new ImportResponse(csvService.importBooks(decode(body, charset)));
    }

    /** Rejects undecodable bytes, rather than silently storing replacement characters. */
    private static String decode(byte[] body, Charset charset) {
        try {
            return charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset);
        }
    }
}
