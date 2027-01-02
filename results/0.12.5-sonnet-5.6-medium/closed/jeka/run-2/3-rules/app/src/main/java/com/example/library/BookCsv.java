package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** CSV representation of books. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    record Row(String title, String author) {
    }

    private BookCsv() {
    }

    static byte[] write(List<Book> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Reads the whole file before returning, so that an invalid line rejects it entirely. Blank lines are skipped. */
    static List<Row> read(byte[] csv) {
        if (csv == null) {
            throw missingValue("Empty body");
        }
        String text = decode(csv);
        if (text.startsWith("\uFEFF")) { // byte order mark, written by Excel among others
            text = text.substring(1);
        }
        try {
            List<CSVRecord> records = CSVFormat.DEFAULT.parse(new StringReader(text)).getRecords();
            if (records.isEmpty()) {
                throw missingValue("First line must be: title,author");
            }
            if (!records.getFirst().toList().equals(IMPORT_HEADER)) {
                throw badRequest("First line must be: title,author");
            }
            List<CSVRecord> lines = records.subList(1, records.size());
            // A missing or blank value wins over other errors, wherever it is in the file
            if (lines.stream().anyMatch(BookCsv::hasMissingValue)) {
                throw missingValue("Missing or blank title or author");
            }
            List<Row> rows = new ArrayList<>();
            for (CSVRecord record : lines) {
                if (record.size() != IMPORT_HEADER.size()
                        || record.get(0).length() > 255 || record.get(1).length() > 255) {
                    // The header is record 1
                    throw badRequest("Invalid record " + record.getRecordNumber());
                }
                rows.add(new Row(record.get(0), record.get(1)));
            }
            return rows;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static String decode(byte[] csv) {
        try {
            // Unlike 'new String(...)', a new decoder fails on invalid input instead of replacing it
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
        } catch (CharacterCodingException e) {
            throw badRequest("Body is not valid UTF-8");
        }
    }

    private static boolean hasMissingValue(CSVRecord record) {
        return record.size() < IMPORT_HEADER.size() || record.get(0).isBlank() || record.get(1).isBlank();
    }

    private static ResponseStatusException missingValue(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
