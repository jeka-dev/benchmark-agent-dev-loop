package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Conversion between books and UTF-8 CSV. */
final class BookCsv {

    record Row(String title, String author) {
    }

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255;

    private BookCsv() {
    }

    static byte[] write(List<BookResponse> books) {
        var out = new StringWriter();
        var format = CSVFormat.RFC4180.builder().setHeader("id", "title", "author", "available").get();
        try (var printer = new CSVPrinter(out, format)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses and validates the whole document, so that nothing is imported if any line is invalid. */
    static List<Row> read(byte[] csv) {
        try (var parser = CSVParser.parse(new StringReader(decode(csv)), CSVFormat.RFC4180)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be: title,author");
            }
            var rows = new ArrayList<Row>();
            while (records.hasNext()) {
                rows.add(toRow(records.next()));
            }
            return rows;
        } catch (IOException | UncheckedIOException e) {
            // The parser reports syntax errors, such as an unclosed quote, this way.
            throw badRequest("Malformed CSV");
        }
    }

    private static Row toRow(CSVRecord record) {
        // The header is record 1. A quoted line break makes record and line numbers differ.
        long number = record.getRecordNumber();
        // An absent value (a short line, or an empty one) counts the same as a blank one.
        String title = record.size() > 0 ? record.get(0) : "";
        String author = record.size() > 1 ? record.get(1) : "";
        if (title.isBlank() || author.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Record " + number + ": title and author must not be blank");
        }
        if (record.size() > 2) {
            throw badRequest("Record " + number + ": expected only a title and an author");
        }
        if (title.length() > MAX_LENGTH || author.length() > MAX_LENGTH) {
            throw badRequest("Record " + number + ": title and author are limited to " + MAX_LENGTH + " characters");
        }
        return new Row(title, author);
    }

    private static String decode(byte[] csv) {
        try {
            // Unlike new String(...), a new decoder rejects invalid bytes instead of replacing them.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The CSV must be UTF-8");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
