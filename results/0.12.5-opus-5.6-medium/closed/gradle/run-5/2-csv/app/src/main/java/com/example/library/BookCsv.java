package com.example.library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Reads every book, failing with a 400 if any line is invalid. */
    public List<BookRequest> read(byte[] csv) {
        List<CSVRecord> records = parse(decode(csv));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord row : records.subList(1, records.size())) {
            books.add(toBook(row));
        }
        return books;
    }

    private BookRequest toBook(CSVRecord row) {
        if (row.size() != IMPORT_HEADER.size()) {
            throw badRequest("Record " + row.getRecordNumber() + ": expected 2 values but found " + row.size());
        }
        BookRequest book = new BookRequest(row.get(0), row.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        if (!violations.isEmpty()) {
            ConstraintViolation<BookRequest> violation = violations.iterator().next();
            throw badRequest("Record " + row.getRecordNumber() + ": "
                    + violation.getPropertyPath() + " " + violation.getMessage());
        }
        return book;
    }

    private static String decode(byte[] csv) {
        try {
            // Unlike new String(...), a new decoder rejects malformed input instead of replacing it
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheets commonly start UTF-8 files with a byte order mark
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The CSV is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(new StringReader(csv), CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("The CSV is malformed");
        }
    }

    private static ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
