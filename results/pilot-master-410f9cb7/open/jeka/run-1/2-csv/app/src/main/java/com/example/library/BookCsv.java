package com.example.library;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import com.example.library.LibraryController.BookRequest;
import com.example.library.LibraryController.BookResponse;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Reads and writes books as CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .get();

    /** Excel starts the UTF-8 files it saves with this character. */
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads the books to create. Empty lines are ignored.
     *
     * @throws InvalidCsvException if any line is invalid
     */
    List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
    }

    private BookRequest toBook(CSVRecord record) {
        long bookNumber = record.getRecordNumber() - 1; // the header is the first record
        if (record.size() != IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Book %d: expected %d values but found %d"
                    .formatted(bookNumber, IMPORT_HEADER.size(), record.size()));
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        validator.validate(book).stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException("Book %d: %s %s"
                    .formatted(bookNumber, violation.getPropertyPath(), violation.getMessage()));
        });
        return book;
    }

}
