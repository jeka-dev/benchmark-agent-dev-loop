package com.example.library.book;

import com.example.library.book.BookController.CreateBookRequest;
import com.example.library.error.BadRequestException;
import com.example.library.error.UnprocessableException;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookCsvController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    record ImportResponse(int imported) {
    }

    private final BookRepository books;
    private final BookMapper mapper;
    private final Validator validator;

    BookCsvController(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export() throws IOException {
        StringWriter csv = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : mapper.toResponses(books.findAll(Sort.by("id")))) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        }
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** All lines are validated before anything is saved, so a bad file imports nothing. */
    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importBooks(@RequestBody(required = false) byte[] body) {
        List<Book> parsed = parse(decode(body));
        books.saveAll(parsed);
        return new ImportResponse(parsed.size());
    }

    private static String decode(byte[] body) {
        if (body == null) {
            throw new UnprocessableException("Empty CSV body");
        }
        try {
            // A new decoder rejects invalid bytes instead of silently replacing them.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("CSV body is not valid UTF-8");
        }
    }

    private List<Book> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(new StringReader(csv), CSVFormat.DEFAULT)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw new BadRequestException("The first line must be: title,author");
            }
            List<Book> result = new ArrayList<>();
            while (records.hasNext()) {
                result.add(toBook(records.next()));
            }
            return result;
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private Book toBook(CSVRecord record) {
        if (record.size() < IMPORT_HEADER.size()) {
            throw new UnprocessableException("Record " + record.getRecordNumber() + ": missing value");
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": expected 2 values");
        }
        var request = new CreateBookRequest(record.get(0), record.get(1));
        if (!validator.validate(request).isEmpty()) {
            throw new UnprocessableException("Record " + record.getRecordNumber() + ": blank title or author");
        }
        return new Book(request.title(), request.author());
    }
}
