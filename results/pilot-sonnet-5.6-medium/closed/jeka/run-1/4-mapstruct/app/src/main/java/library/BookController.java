package library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/books")
class BookController {

    record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record ImportResult(int imported) {
    }

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LibraryService library;
    private final BookMapper mapper;

    BookController(LibraryService library, BookMapper mapper) {
        this.library = library;
        this.mapper = mapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody NewBook request) {
        return mapper.toResponse(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookResponse> list() {
        return mapper.toResponses(library.listBooks());
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export() {
        String csv = BookCsv.write(mapper.toResponses(library.listBooks()));
        return ResponseEntity.ok().contentType(TEXT_CSV_UTF8).body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResult importCsv(@RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType,
            @RequestBody byte[] body) {
        return new ImportResult(library.importBooks(BookCsv.read(decode(body, contentType.getCharset()))));
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return mapper.toResponse(library.getBook(id));
    }

    /** UTF-8 unless the request says otherwise. Without this, Spring would read text as ISO-8859-1. */
    private static String decode(byte[] body, Charset charset) {
        try {
            String text = (charset == null ? StandardCharsets.UTF_8 : charset)
                    .newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheets often start UTF-8 files with a byte order mark
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The body is not in the expected charset");
        }
    }
}
