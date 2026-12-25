package com.example.library;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    // Empty lines are kept so that they are rejected as blank rows instead of silently skipped.
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    byte[] write(List<Book> books) {
        var bytes = new ByteArrayOutputStream();
        try (var printer = new CSVPrinter(new OutputStreamWriter(bytes, StandardCharsets.UTF_8), CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Parses the whole file before returning, so one bad line rejects all of it. */
    List<Book> read(byte[] body) {
        // A new decoder reports malformed input instead of replacing it.
        var reader = new InputStreamReader(new ByteArrayInputStream(body), StandardCharsets.UTF_8.newDecoder());
        try (CSVParser parser = IMPORT_FORMAT.parse(reader)) {
            var records = parser.iterator();
            if (!records.hasNext() || !isHeader(records.next())) {
                throw badRequest("The first line must be: title,author");
            }
            var books = new ArrayList<Book>();
            while (records.hasNext()) {
                CSVRecord record = records.next();
                long number = record.getRecordNumber();
                if (record.size() > 2) {
                    throw badRequest("Record " + number + " has more than 2 values");
                }
                if (record.size() < 2 || record.stream().anyMatch(String::isBlank)) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                            "Record " + number + " has a missing or blank value");
                }
                books.add(new Book(validLength(record.get(0), number), validLength(record.get(1), number)));
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("The body is not valid UTF-8 CSV");
        }
    }

    private static boolean isHeader(CSVRecord record) {
        List<String> values = new ArrayList<>(record.toList());
        // Spreadsheet programs often start UTF-8 files with a byte order mark.
        values.set(0, values.get(0).replaceFirst("^\uFEFF", ""));
        return values.equals(IMPORT_HEADER);
    }

    private static String validLength(String value, long recordNumber) {
        if (value.length() > 255) {
            throw badRequest("Record " + recordNumber + " has a value longer than 255 characters");
        }
        return value;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
