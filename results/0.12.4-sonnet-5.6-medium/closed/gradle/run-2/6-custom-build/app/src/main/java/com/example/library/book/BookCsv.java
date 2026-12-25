package com.example.library.book;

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
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255;

    // Empty lines are kept so that they are rejected as blank rather than silently skipped.
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    String write(List<Book> books) {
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

    /** Reads all books, or throws a 422 error for a missing or blank value and a 400 error for other problems. */
    List<Book> read(byte[] body) {
        if (body == null || body.length == 0) {
            throw missingValue("The file is empty");
        }
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be: title,author");
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            // Record 1 is the header. A record may span several lines, so this is not a line number.
            String where = "Record " + record.getRecordNumber() + ": ";
            if (record.size() > IMPORT_HEADER.size()) {
                throw badRequest(where + "expected only a title and an author");
            }
            String title = record.get(0);
            String author = record.size() > 1 ? record.get(1) : "";
            if (title.isBlank() || author.isBlank()) {
                throw missingValue(where + "title and author must not be blank");
            }
            if (title.length() > MAX_LENGTH || author.length() > MAX_LENGTH) {
                throw badRequest(where + "title and author are limited to " + MAX_LENGTH + " characters");
            }
            books.add(new Book(title, author));
        }
        return books;
    }

    private static String decode(byte[] body) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try {
            return IMPORT_FORMAT.parse(new StringReader(text)).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static ResponseStatusException missingValue(String detail) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, detail);
    }

    private static ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
