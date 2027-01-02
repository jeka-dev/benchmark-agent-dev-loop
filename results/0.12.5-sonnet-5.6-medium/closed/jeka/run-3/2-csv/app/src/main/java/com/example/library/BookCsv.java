package com.example.library;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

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
        return records.stream().skip(1).map(BookCsv::toRow).toList();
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

    private static Row toRow(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw invalid("Record " + record.getRecordNumber() + ": expected 2 values");
        }
        Row row = new Row(record.get(0), record.get(1));
        if (!isValid(row.title()) || !isValid(row.author())) {
            throw invalid("Record " + record.getRecordNumber() + ": blank or too long value");
        }
        return row;
    }

    private static boolean isValid(String value) {
        return !value.isBlank() && value.length() <= 255;
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(BAD_REQUEST, reason);
    }
}
