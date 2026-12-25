package org.example.library.book;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.example.library.BadRequestException;
import org.example.library.MissingValueException;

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

    /**
     * Reads all the books, or throws a {@link MissingValueException} if a title or an author is missing or blank,
     * and a {@link BadRequestException} if the file is invalid in another way.
     */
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
            books.add(toBook(record));
        }
        return books;
    }

    private static Book toBook(CSVRecord record) {
        String line = "Record " + record.getRecordNumber() + ": ";
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(line + "too many values");
        }
        for (int column = 0; column < IMPORT_HEADER.size(); column++) {
            if (column >= record.size() || record.get(column).isBlank()) {
                throw new MissingValueException(line + IMPORT_HEADER.get(column) + " is missing or blank");
            }
        }
        for (int column = 0; column < IMPORT_HEADER.size(); column++) {
            if (record.get(column).length() > MAX_LENGTH) {
                throw new BadRequestException(line + IMPORT_HEADER.get(column) + " exceeds " + MAX_LENGTH + " characters");
            }
        }
        return new Book(record.get(0), record.get(1));
    }
}
