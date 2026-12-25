package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final int MAX_LENGTH = 255;

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        var out = new StringBuilder();
        var format = CSVFormat.DEFAULT.builder().setHeader("id", "title", "author", "available").get();
        try (var printer = new CSVPrinter(out, format)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses and validates the whole file, so that nothing is returned if any line is bad. */
    static List<CreateBookRequest> read(byte[] body, Charset charset) {
        List<CSVRecord> records = parse(decode(body, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(List.of("title", "author"))) {
            throw badRequest("The first line must be: title,author");
        }
        var books = new ArrayList<CreateBookRequest>();
        for (CSVRecord record : records.subList(1, records.size())) {
            // Record 1 is the header. A quoted value may span lines, so count records, not lines.
            String where = "Record " + record.getRecordNumber() + ": ";
            if (record.size() > 2) {
                throw badRequest(where + "expected 2 values, found " + record.size());
            }
            if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        where + "title and author must not be missing or blank");
            }
            String title = record.get(0);
            String author = record.get(1);
            if (title.length() > MAX_LENGTH || author.length() > MAX_LENGTH) {
                throw badRequest(where + "title and author are limited to " + MAX_LENGTH + " characters");
            }
            books.add(new CreateBookRequest(title, author));
        }
        return books;
    }

    private static String decode(byte[] body, Charset charset) {
        if (body == null) {
            return "";
        }
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset.name());
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (var parser = CSVParser.parse(new StringReader(text), CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
