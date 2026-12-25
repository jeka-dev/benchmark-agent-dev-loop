package org.example.library.book;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.example.library.BadRequestException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final int MAX_LENGTH = 255;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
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

    /** Reads all the books, or throws a {@link BadRequestException} if any line is invalid. */
    static List<Book> read(String csv) {
        // Spreadsheet applications often start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        List<CSVRecord> records;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage(), e);
        }
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            if (record.size() != IMPORT_HEADER.size()) {
                throw new BadRequestException("Record " + record.getRecordNumber() + ": expected a title and an author");
            }
            books.add(new Book(value(record, 0), value(record, 1)));
        }
        return books;
    }

    private static String value(CSVRecord record, int column) {
        String value = record.get(column);
        if (value.isBlank() || value.length() > MAX_LENGTH) {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": " + IMPORT_HEADER.get(column)
                    + " must have 1 to " + MAX_LENGTH + " characters and not be blank");
        }
        return value;
    }
}
