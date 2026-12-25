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

    static byte[] write(List<BookResponse> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Reads the whole content, and fails if any part of it is invalid: with a 422 if a value is missing or blank,
     * with a 400 otherwise.
     */
    static List<Row> read(byte[] content) {
        try (CSVParser parser = IMPORT_FORMAT.parse(new StringReader(decode(content)))) {
            List<CSVRecord> records = parser.getRecords();
            if (records.isEmpty()) {
                throw missingValue("The content is empty");
            }
            if (!records.getFirst().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be: title,author");
            }
            List<CSVRecord> lines = records.subList(1, records.size());
            // Missing values are looked for first, so that they give a 422 whatever the other errors
            for (CSVRecord line : lines) {
                if (line.size() < 2 || line.get(0).isBlank() || line.get(1).isBlank()) {
                    // The header is record 1
                    throw missingValue("Missing or blank value in record " + line.getRecordNumber());
                }
            }
            List<Row> rows = new ArrayList<>();
            for (CSVRecord line : lines) {
                if (line.size() > 2 || line.get(0).length() > 255 || line.get(1).length() > 255) {
                    throw badRequest("Invalid record " + line.getRecordNumber());
                }
                rows.add(new Row(line.get(0), line.get(1)));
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

    private static ResponseStatusException missingValue(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
