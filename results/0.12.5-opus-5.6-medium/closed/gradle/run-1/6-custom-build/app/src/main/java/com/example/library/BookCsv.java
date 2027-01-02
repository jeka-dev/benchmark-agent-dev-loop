package com.example.library;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Converts books to and from CSV (RFC 4180, UTF-8). */
final class BookCsv {

    private static final int MAX_LENGTH = 255;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");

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

    /** Parses every line before returning, so that an invalid file yields no books at all. */
    static List<Book> read(byte[] content) {
        List<CSVRecord> records = parse(decode(content));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be: title,author");
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static Book toBook(CSVRecord record) {
        String position = "Record " + record.getRecordNumber() + ": ";
        for (int i = 0; i < IMPORT_HEADER.size(); i++) {
            if (i >= record.size() || record.get(i).isBlank()) {
                throw new MissingValueException(position + IMPORT_HEADER.get(i) + " must not be blank");
            }
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(position + "expected 2 values, got " + record.size());
        }
        for (int i = 0; i < IMPORT_HEADER.size(); i++) {
            if (record.get(i).length() > MAX_LENGTH) {
                throw new InvalidCsvException(
                        position + IMPORT_HEADER.get(i) + " must not exceed " + MAX_LENGTH + " characters");
            }
        }
        return new Book(record.get(0), record.get(1));
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV");
        }
    }

    private static String decode(byte[] content) {
        try {
            String csv = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheets commonly start UTF-8 files with a byte order mark.
            return csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The CSV must be encoded in UTF-8");
        }
    }
}
