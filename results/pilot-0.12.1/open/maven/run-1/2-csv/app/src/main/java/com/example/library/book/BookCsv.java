package com.example.library.book;

import com.example.library.error.InvalidCsvException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public String write(List<BookResponse> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /**
     * Reads the books to create, applying the same rules as {@code POST /books}.
     *
     * @throws InvalidCsvException if the CSV is malformed or any book is invalid
     */
    public List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheet applications often start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, FORMAT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
    }

    private BookRequest toBook(CSVRecord record) {
        // The header is record 1
        long bookNumber = record.getRecordNumber() - 1;
        if (record.size() != IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Book %d: expected %d values but found %d"
                    .formatted(bookNumber, IMPORT_HEADER.size(), record.size()));
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        if (!violations.isEmpty()) {
            ConstraintViolation<BookRequest> violation = violations.iterator().next();
            throw new InvalidCsvException("Book %d: %s %s"
                    .formatted(bookNumber, violation.getPropertyPath(), violation.getMessage()));
        }
        return book;
    }
}
