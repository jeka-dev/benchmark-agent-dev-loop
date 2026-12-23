package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV (RFC 4180: comma separated, CRLF line ends, quotes only where needed). */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // cannot happen when writing to a StringBuilder
        }
        return csv.toString();
    }

    /** Parses and validates the whole document, so that callers get either every book or an exception. */
    List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets commonly put a byte order mark in front of UTF-8 files.
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(new StringReader(content), CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV", e);
        }
    }

    private BookRequest toBook(CSVRecord record) {
        // Record 1 is the header, so the first book is record 2.
        String position = "Record " + record.getRecordNumber() + ": ";
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(
                    position + "expected " + IMPORT_HEADER.size() + " values but found " + record.size());
        }
        // A line with a single value has no author, which validation reports like a blank one.
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        var violations = validator.validate(book);
        if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw new MissingValueException(position + describe(violations));
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(position + describe(violations));
        }
        return book;
    }

    private static String describe(Iterable<ConstraintViolation<BookRequest>> violations) {
        List<String> messages = new ArrayList<>();
        violations.forEach(v -> messages.add(v.getPropertyPath() + " " + v.getMessage()));
        return messages.stream().sorted().collect(Collectors.joining(", "));
    }
}
