package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Conversion between books and CSV text. */
final class BookCsv {

    record Row(String title, String author) {
    }

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Parses the whole document, and rejects it as a whole if anything in it is invalid. */
    static List<Row> read(String csv) {
        // Spreadsheet programs often start UTF-8 files with a byte order mark
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        List<CSVRecord> records;
        try (CSVParser parser = CSVParser.parse(new StringReader(content), CSVFormat.DEFAULT)) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        return records.stream().skip(1).map(BookCsv::toRow).toList();
    }

    private static Row toRow(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw badRequest("Too many values at record " + record.getRecordNumber());
        }
        if (record.size() < IMPORT_HEADER.size() || record.stream().anyMatch(String::isBlank)) {
            throw error(HttpStatus.UNPROCESSABLE_CONTENT, "Missing value at record " + record.getRecordNumber());
        }
        if (record.stream().anyMatch(value -> value.length() > 255)) {
            throw badRequest("Value too long at record " + record.getRecordNumber());
        }
        return new Row(record.get(0), record.get(1));
    }

    private static ResponseStatusException badRequest(String reason) {
        return error(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException error(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
