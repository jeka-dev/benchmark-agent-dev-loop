package com.example.library;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    // Empty lines are kept so that they are rejected like any other line without a title and author.
    private static final CSVFormat IMPORT_FORMAT =
            CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    static String write(List<BookResponse> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses and validates the whole document; any invalid line rejects all of it (422 if blank, else 400). */
    List<BookRequest> read(byte[] body, Charset charset) {
        try (CSVParser parser = CSVParser.parse(new StringReader(decode(body, charset)), IMPORT_FORMAT)) {
            var records = parser.iterator();
            List<String> header = records.hasNext() ? records.next().toList() : List.of();
            if (header.stream().allMatch(String::isBlank)) {
                throw missingValue("The first line must be title,author");
            }
            if (!header.equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            List<BookRequest> books = new ArrayList<>();
            while (records.hasNext()) {
                books.add(toBook(records.next()));
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private BookRequest toBook(CSVRecord record) {
        // The header is record 1.
        String position = "Record " + record.getRecordNumber();
        if (record.size() > IMPORT_HEADER.size()) {
            throw badRequest(position + " must have exactly two values: title,author");
        }
        // A line that stops short is missing its author.
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        var violations = validator.validate(book);
        if (violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw missingValue(position + ": title and author must not be blank");
        }
        if (!violations.isEmpty()) {
            throw badRequest(position + ": title and author must be at most 255 characters");
        }
        return book;
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // Unlike new String(...), this rejects invalid bytes instead of replacing them.
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset.name());
        }
    }

    private static ResponseStatusException missingValue(String message) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
