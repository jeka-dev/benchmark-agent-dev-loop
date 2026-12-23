package com.example.library;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final int MAX_LENGTH = 255;

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private BookCsv() {
    }

    static String write(List<Book> books) {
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

    /** Reads all the books, or throws an {@link InvalidCsvException} if any line is invalid. Empty lines are ignored. */
    static List<Book> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            if (record.size() != IMPORT_HEADER.size()) {
                throw new InvalidCsvException("Record " + record.getRecordNumber() + " must have a title and an author");
            }
            books.add(new Book(validValue(record, 0), validValue(record, 1)));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets often start UTF-8 files with this mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
    }

    private static String validValue(CSVRecord record, int column) {
        String value = record.get(column);
        if (value.isBlank() || value.length() > MAX_LENGTH) {
            throw new InvalidCsvException("Record " + record.getRecordNumber() + ": " + IMPORT_HEADER.get(column)
                    + " must not be blank nor exceed " + MAX_LENGTH + " characters");
        }
        return value;
    }

}
