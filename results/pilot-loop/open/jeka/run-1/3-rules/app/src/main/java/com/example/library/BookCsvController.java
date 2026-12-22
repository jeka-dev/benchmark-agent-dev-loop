package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/books")
class BookCsvController {

    record ImportResponse(int imported) {
    }

    private final LibraryService library;

    private final BookCsv bookCsv;

    BookCsvController(LibraryService library, BookCsv bookCsv) {
        this.library = library;
        this.bookCsv = bookCsv;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportBooks() {
        return bookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/import", consumes = "text/csv", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(RequestEntity<byte[]> request) {
        return new ImportResponse(library.importBooks(bookCsv.read(decode(request))));
    }

    /** Decodes the body as UTF-8, unless the request states another charset. */
    private static String decode(RequestEntity<byte[]> request) {
        byte[] body = request.getBody();
        if (body == null) {
            return "";
        }
        MediaType contentType = request.getHeaders().getContentType();
        Charset charset = contentType == null || contentType.getCharset() == null
                ? StandardCharsets.UTF_8
                : contentType.getCharset();
        try {
            return charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The body is not valid " + charset + " text", e);
        }
    }

}
