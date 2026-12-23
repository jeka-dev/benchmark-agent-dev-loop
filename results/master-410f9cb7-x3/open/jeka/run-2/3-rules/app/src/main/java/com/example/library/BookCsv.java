package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import com.example.library.BookController.BookRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Writes and reads books as CSV (RFC 4180). */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Reads all the books, with the same rules as for the creation of a single one. Empty lines are ignored. */
    List<BookRequest> read(String csv) {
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
        // Spreadsheets often start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(content))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
    }

    private BookRequest toBook(CSVRecord record) {
        // The header is a record too: books are numbered from 1
        String name = "Book " + (record.getRecordNumber() - 1);
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(name + ": expected " + IMPORT_HEADER.size() + " values but got " + record.size());
        }
        BookRequest book = new BookRequest(valueAt(record, 0), valueAt(record, 1));
        String otherError = null;
        for (ConstraintViolation<BookRequest> violation : validator.validate(book)) {
            String error = name + ": " + violation.getPropertyPath() + " " + violation.getMessage();
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new BlankValueException(error);
            }
            otherError = error;
        }
        if (otherError != null) {
            throw new InvalidCsvException(otherError);
        }
        return book;
    }

    /** Returns null for a line too short to have this value. */
    private static String valueAt(CSVRecord record, int index) {
        return index < record.size() ? record.get(index) : null;
    }

}
