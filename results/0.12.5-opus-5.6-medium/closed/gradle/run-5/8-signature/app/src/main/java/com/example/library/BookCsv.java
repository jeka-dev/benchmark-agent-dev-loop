package com.example.library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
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

    /** Reads every book, failing with a 422 if a value is missing or blank, or a 400 if the CSV is otherwise invalid. */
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
            HttpStatus status = row.size() < IMPORT_HEADER.size()
                    ? HttpStatus.UNPROCESSABLE_CONTENT
                    : HttpStatus.BAD_REQUEST;
            throw new ResponseStatusException(status,
                    "Record " + row.getRecordNumber() + ": expected 2 values but found " + row.size());
        }
        BookRequest book = new BookRequest(row.get(0), row.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        // A blank value takes precedence over any other problem in the record
        violations.stream().filter(BookCsv::isBlank).findFirst().ifPresent(violation -> {
            throw invalid(HttpStatus.UNPROCESSABLE_CONTENT, row, violation);
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw invalid(HttpStatus.BAD_REQUEST, row, violation);
        });
        return book;
    }

    private static boolean isBlank(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static ResponseStatusException invalid(
            HttpStatus status, CSVRecord row, ConstraintViolation<?> violation) {
        return new ResponseStatusException(status, "Record " + row.getRecordNumber() + ": "
                + violation.getPropertyPath() + " " + violation.getMessage());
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
