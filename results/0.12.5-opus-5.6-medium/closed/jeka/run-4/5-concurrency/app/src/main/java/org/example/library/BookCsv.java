package org.example.library;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV (RFC 4180). */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255; // default length of the database columns
    private static final String BYTE_ORDER_MARK = "\uFEFF"; // written by some spreadsheets

    private BookCsv() {
    }

    static String write(List<Book> books) {
        StringWriter out = new StringWriter();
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

    /** Parses the whole content, failing on the first invalid line: 422 if a value is missing or blank, else 400. */
    static List<Book> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(content, charset);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be 'title,author'", null);
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            if (record.size() > IMPORT_HEADER.size()) {
                throw badRequest("Record " + record.getRecordNumber() + ": expected 2 values but got "
                        + record.size(), null);
            }
            books.add(new Book(validValue(record, 0), validValue(record, 1)));
        }
        return books;
    }

    private static List<CSVRecord> parse(byte[] content, Charset charset) {
        try {
            // Unlike new String(...), a new decoder rejects malformed input
            String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            if (text.startsWith(BYTE_ORDER_MARK)) {
                text = text.substring(1);
            }
            try (CSVParser parser = CSVParser.parse(text, CSVFormat.DEFAULT)) {
                return parser.getRecords();
            }
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV content", e);
        }
    }

    private static String validValue(CSVRecord record, int index) {
        String value = index < record.size() ? record.get(index) : ""; // short line: missing value
        String location = "Record " + record.getRecordNumber() + ": " + IMPORT_HEADER.get(index);
        if (value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, location + " must not be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw badRequest(location + " must not exceed " + MAX_LENGTH + " characters", null);
        }
        return value;
    }

    private static ResponseStatusException badRequest(String reason, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason, cause);
    }
}
