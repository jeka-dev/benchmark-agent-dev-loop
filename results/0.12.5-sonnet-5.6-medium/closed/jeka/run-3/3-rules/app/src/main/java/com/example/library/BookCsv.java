package com.example.library;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_CONTENT;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.server.ResponseStatusException;

/** CSV representation of books. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    record Row(String title, String author) {
    }

    private BookCsv() {
    }

    static String write(List<Book> books) {
        StringBuilder out = new StringBuilder();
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

    /** Parses and validates a whole import file, so that nothing is created if any line is invalid. */
    static List<Row> read(byte[] csv) {
        List<CSVRecord> records = parse(decode(csv));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw invalid("The first line must be: title,author");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // Checked on all lines first: a missing value is reported whatever else is wrong with other lines
        lines.forEach(BookCsv::requireValues);
        return lines.stream().map(BookCsv::toRow).toList();
    }

    private static String decode(byte[] csv) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheets often start UTF-8 files with a byte order mark
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw invalid("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try {
            return CSVFormat.DEFAULT.parse(new StringReader(text)).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw invalid("Malformed CSV");
        }
    }

    private static void requireValues(CSVRecord record) {
        if (record.size() < IMPORT_HEADER.size() || record.get(0).isBlank() || record.get(1).isBlank()) {
            throw new ResponseStatusException(UNPROCESSABLE_CONTENT,
                    "Record " + record.getRecordNumber() + ": missing or blank value");
        }
    }

    private static Row toRow(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw invalid("Record " + record.getRecordNumber() + ": expected 2 values");
        }
        if (record.get(0).length() > 255 || record.get(1).length() > 255) {
            throw invalid("Record " + record.getRecordNumber() + ": too long value");
        }
        return new Row(record.get(0), record.get(1));
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(BAD_REQUEST, reason);
    }
}
