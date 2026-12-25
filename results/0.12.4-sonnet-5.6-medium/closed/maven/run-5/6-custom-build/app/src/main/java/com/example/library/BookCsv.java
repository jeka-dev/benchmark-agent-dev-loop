package com.example.library;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringWriter;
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

    /** Empty lines are kept, so that they are rejected like any other line without title and author. */
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public String write(List<BookResponse> books) {
        StringWriter out = new StringWriter();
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

    /** Reads and validates the whole file; any invalid line rejects all of it. */
    public List<BookRequest> read(byte[] body, Charset charset) {
        try (CSVParser parser = CSVParser.parse(decode(body, charset), IMPORT_FORMAT)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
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
        // A column that the line does not have counts as a missing value.
        BookRequest book = new BookRequest(
                record.size() > 0 ? record.get(0) : "",
                record.size() > 1 ? record.get(1) : "");
        var violations = validator.validate(book);
        if (violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Missing or blank value in record " + record.getRecordNumber());
        }
        if (!violations.isEmpty() || record.size() > IMPORT_HEADER.size()) {
            throw badRequest("Invalid book in record " + record.getRecordNumber());
        }
        return book;
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset.name());
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
