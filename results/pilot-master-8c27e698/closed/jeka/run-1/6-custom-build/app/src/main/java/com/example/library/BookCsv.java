package com.example.library;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.UncheckedIOException;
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

    /**
     * Reads all the books. Empty lines are ignored.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException   if the content is invalid otherwise
     */
    static List<Book> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(BookCsv::toBook).toList();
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

    private static Book toBook(CSVRecord record) {
        String line = "Record " + record.getRecordNumber();
        List<String> values = record.toList();
        if (values.size() < IMPORT_HEADER.size()
                || values.stream().limit(IMPORT_HEADER.size()).anyMatch(String::isBlank)) {
            throw new MissingValueException(line + " must have a title and an author");
        }
        if (values.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(line + " has too many values");
        }
        if (values.stream().anyMatch(value -> value.length() > MAX_LENGTH)) {
            throw new InvalidCsvException(line + " has a value exceeding " + MAX_LENGTH + " characters");
        }
        return new Book(values.get(0), values.get(1));
    }

}
