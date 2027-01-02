package com.example.library;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Reads all the books, or fails if any line is invalid. Empty lines are skipped. */
    List<Book> read(String csv) {
        // Spreadsheets such as Excel start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        List<CSVRecord> records;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be: title,author");
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    private Book toBook(CSVRecord record) {
        String position = "Record " + record.getRecordNumber();
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(position + " has more than 2 values");
        }
        // Same rules as for a book created with JSON
        String author = record.size() > 1 ? record.get(1) : null;
        var request = new LibraryController.BookRequest(record.get(0), author);
        var violations = validator.validate(request);
        if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw new MissingValueException(position + " has a missing or blank title or author");
        }
        if (!violations.isEmpty()) {
            throw new InvalidCsvException(position + " has an invalid title or author");
        }
        return new Book(request.title(), request.author());
    }
}
