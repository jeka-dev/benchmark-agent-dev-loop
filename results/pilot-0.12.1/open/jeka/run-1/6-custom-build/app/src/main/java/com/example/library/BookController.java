package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
class BookController {

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    record ImportResponse(int imported) {
    }

    private static final String TEXT_CSV = "text/csv";

    private final LibraryService library;

    private final BookMapper mapper;

    private final BookCsv bookCsv;

    BookController(LibraryService library, BookMapper mapper, BookCsv bookCsv) {
        this.library = library;
        this.mapper = mapper;
        this.bookCsv = bookCsv;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookDto create(@Valid @RequestBody BookRequest request) {
        return mapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookDto> list() {
        return mapper.toDtos(library.listBooks());
    }

    @GetMapping("/{id}")
    BookDto get(@PathVariable long id) {
        return mapper.toDto(library.getBook(id));
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> exportCsv() {
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.parseMediaType(TEXT_CSV), StandardCharsets.UTF_8))
                .body(bookCsv.write(library.listBooks()).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(path = "/import", consumes = TEXT_CSV)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(HttpEntity<byte[]> request) {
        MediaType contentType = request.getHeaders().getContentType();
        Charset charset = contentType == null || contentType.getCharset() == null
                ? StandardCharsets.UTF_8 : contentType.getCharset();
        byte[] csv = request.getBody() == null ? new byte[0] : request.getBody();
        List<Book> books = bookCsv.read(csv, charset);
        library.addBooks(books);
        return new ImportResponse(books.size());
    }

}
