package com.example.library;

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
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses and validates the whole file, so that nothing is saved if any line is bad. */
    public List<BookRequest> read(byte[] body) {
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        List<BookRequest> books = new ArrayList<>();
        // Held back until every line is read: a blank value anywhere takes precedence (422).
        ResponseStatusException invalid = null;
        for (CSVRecord record : records.subList(1, records.size())) {
            // The header is record 1. A record spans several lines if a quoted value has line breaks.
            String where = "Record " + record.getRecordNumber();
            if (record.size() > IMPORT_HEADER.size()) {
                invalid = badRequest(where + " has more than a title and an author");
                continue;
            }
            // A line with a single value, or an empty line, lacks a value.
            if (record.size() < IMPORT_HEADER.size() || record.get(0).isBlank() || record.get(1).isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        where + " has a missing or blank title or author");
            }
            BookRequest book = new BookRequest(record.get(0), record.get(1));
            if (!validator.validate(book).isEmpty()) {
                invalid = badRequest(where + " has an overlong title or author");
            }
            books.add(book);
        }
        if (invalid != null) {
            throw invalid;
        }
        return books;
    }

    private static String decode(byte[] body) {
        try {
            // A new decoder reports invalid bytes instead of silently replacing them.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (var parser = CSVFormat.RFC4180.parse(new StringReader(text))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
