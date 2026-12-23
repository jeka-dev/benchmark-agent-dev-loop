package library;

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

    private final BookMapper bookMapper;

    BookCsvController(LibraryService library, BookCsv bookCsv, BookMapper bookMapper) {
        this.library = library;
        this.bookCsv = bookCsv;
        this.bookMapper = bookMapper;
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    byte[] exportBooks() {
        return bookCsv.write(bookMapper.toDtos(library.listBooks())).getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody byte[] body, @RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType type) {
        Charset charset = type.getCharset() == null ? StandardCharsets.UTF_8 : type.getCharset();
        return new ImportResponse(library.addBooks(bookCsv.read(decode(body, charset))).size());
    }

    /** Fails on invalid bytes, instead of storing replacement characters. */
    private static String decode(byte[] body, Charset charset) {
        try {
            return charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The body is not valid " + charset);
        }
    }

}
