package com.example.library;

import jakarta.validation.Validator;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Conversion between books and their CSV representation. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses and checks the whole document before returning, so an invalid line means no import at all. */
    List<Book> read(String csv) {
        // Spreadsheets often start UTF-8 files with a byte order mark
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        List<CSVRecord> records;
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(content))) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be: title,author");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // Checked on all lines first: a missing or blank value gets 422 whatever else is wrong in other lines
        lines.forEach(BookCsv::requireValues);
        return lines.stream().map(this::toBook).toList();
    }

    private static void requireValues(CSVRecord record) {
        if (record.size() < IMPORT_HEADER.size() || record.get(0).isBlank() || record.get(1).isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Record " + record.getRecordNumber() + " has a missing or blank value");
        }
    }

    private Book toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw badRequest("Record " + record.getRecordNumber() + " must have 2 values");
        }
        // Same rules as for a book created from JSON
        var book = new LibraryController.NewBook(record.get(0), record.get(1));
        if (!validator.validate(book).isEmpty()) {
            throw badRequest("Record " + record.getRecordNumber() + " has a too long value");
        }
        return new Book(book.title(), book.author());
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
