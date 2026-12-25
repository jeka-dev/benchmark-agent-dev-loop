package com.example.library.book;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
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
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/books")
public class BookCsvController {

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    record ImportResponse(int imported) {
    }

    private final BookRepository books;
    private final Validator validator;

    private final BookMapper mapper;

    BookCsvController(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export() throws IOException {
        StringWriter out = new StringWriter();
        try (CSVPrinter csv = new CSVPrinter(out, CSVFormat.RFC4180)) {
            csv.printRecord("id", "title", "author", "available");
            for (BookResponse book : books.findAll(Sort.by("id")).stream().map(mapper::toResponse).toList()) {
                csv.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        }
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .body(out.toString().getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestHeader(HttpHeaders.CONTENT_TYPE) MediaType contentType,
                               @RequestBody byte[] body) {
        Charset charset = contentType.getCharset() != null ? contentType.getCharset() : StandardCharsets.UTF_8;
        // Every line is validated before anything is saved, and saveAll runs in one transaction.
        List<Book> parsed = parse(decode(body, charset));
        books.saveAll(parsed);
        return new ImportResponse(parsed.size());
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // A new decoder reports malformed input instead of silently replacing it.
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("Body is not valid " + charset.name());
        }
    }

    private List<Book> parse(String text) {
        List<CSVRecord> records;
        try {
            records = CSVFormat.RFC4180.parse(new StringReader(text)).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("First line must be: title,author");
        }

        List<Book> parsed = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            // The header is record 1. A quoted line break makes records differ from physical lines.
            String position = "Record " + record.getRecordNumber();
            if (record.size() < IMPORT_HEADER.size()) {
                throw unprocessable(position + " is missing a value");
            }
            if (record.size() > IMPORT_HEADER.size()) {
                throw badRequest(position + " has more than a title and an author");
            }
            var request = new BookController.CreateBookRequest(record.get(0), record.get(1));
            var violations = validator.validate(request);
            if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
                throw unprocessable(position + " has a blank title or author");
            }
            if (!violations.isEmpty()) {
                throw badRequest(position + " has an overlong title or author");
            }
            parsed.add(new Book(request.title(), request.author()));
        }
        return parsed;
    }

    private static ResponseStatusException unprocessable(String detail) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, detail);
    }

    private static ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
