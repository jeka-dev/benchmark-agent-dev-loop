package com.example.library;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.util.List;

/** CSV representation of the books. */
final class BookCsv {

    record Row(String title, String author) {
    }

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    // Empty lines are kept, to be rejected as books without title nor author
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /**
     * Parses the whole content, failing if any part of it is invalid: with a 422 for a missing or blank value,
     * with a 400 otherwise.
     */
    static List<Row> read(byte[] content, Charset charset) {
        // A decoder, unlike a charset, fails on malformed input instead of silently replacing characters
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(content), charset.newDecoder());
             CSVParser parser = IMPORT_FORMAT.parse(reader)) {
            List<CSVRecord> records = parser.getRecords();
            if (records.isEmpty() || !header(records.getFirst()).equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            List<CSVRecord> lines = records.subList(1, records.size());
            // Missing values are looked for first, so that they get a 422 whatever else is wrong
            lines.forEach(BookCsv::requireValues);
            return lines.stream().map(BookCsv::row).toList();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static List<String> header(CSVRecord record) {
        List<String> names = record.toList();
        // Spreadsheet applications often start UTF-8 files with a byte order mark
        names.set(0, names.getFirst().replaceFirst("^\uFEFF", ""));
        return names;
    }

    private static void requireValues(CSVRecord record) {
        if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
            // Record number 1 is the header
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Missing or blank title or author in CSV record " + record.getRecordNumber());
        }
    }

    private static Row row(CSVRecord record) {
        if (record.size() != 2 || record.get(0).length() > 255 || record.get(1).length() > 255) {
            throw badRequest("Invalid book in CSV record " + record.getRecordNumber()
                    + ": expected a title and an author of at most 255 characters");
        }
        return new Row(record.get(0), record.get(1));
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
