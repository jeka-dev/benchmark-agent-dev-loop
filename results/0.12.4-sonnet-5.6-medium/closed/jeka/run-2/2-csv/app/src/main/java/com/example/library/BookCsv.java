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

/** CSV representation of books, in UTF-8. */
final class BookCsv {

    record Row(String title, String author) {
    }

    // Empty lines are not ignored: they are lines with a blank title and author
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.RFC4180.builder().setIgnoreEmptyLines(false).get();

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private BookCsv() {
    }

    static byte[] write(List<Book> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Reads the whole content, and fails with a 400 if any part of it is invalid. */
    static List<Row> read(byte[] content) {
        try (CSVParser parser = IMPORT_FORMAT.parse(new StringReader(decode(content)))) {
            List<CSVRecord> records = parser.getRecords();
            if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be: title,author");
            }
            List<Row> rows = new ArrayList<>();
            for (CSVRecord record : records.subList(1, records.size())) {
                if (record.size() != 2 || !isValid(record.get(0)) || !isValid(record.get(1))) {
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

    private static String decode(byte[] content) {
        try {
            // A new decoder rejects invalid bytes, instead of replacing them
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheets often start UTF-8 files with a byte order mark
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The content is not valid UTF-8");
        }
    }

    private static boolean isValid(String value) {
        return !value.isBlank() && value.length() <= 255;
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
