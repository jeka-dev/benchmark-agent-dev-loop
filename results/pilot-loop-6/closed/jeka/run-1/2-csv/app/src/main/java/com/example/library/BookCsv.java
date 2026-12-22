package com.example.library;

import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final List<String> EXPORT_HEADER = List.of("id", "title", "author", "available");

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord(EXPORT_HEADER);
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Reads all the books, which obey the same rules as the ones created one by one. Empty lines are ignored. */
    List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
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
        // Spreadsheets commonly start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            // Reading a string does not fail: the content is malformed, as with an unclosed quote
            throw new InvalidCsvException("Malformed CSV");
        }
    }

    private BookRequest toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw invalid(record, "expected " + IMPORT_HEADER.size() + " values but found " + record.size());
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        validator.validate(book).stream().findFirst().ifPresent(violation -> {
            throw invalid(record, violation.getPropertyPath() + " " + violation.getMessage());
        });
        return book;
    }

    private static InvalidCsvException invalid(CSVRecord record, String problem) {
        // The header is the first record
        return new InvalidCsvException("Book " + (record.getRecordNumber() - 1) + ": " + problem);
    }

}
