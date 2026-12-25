package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Validator;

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

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses and validates the whole file, so that nothing is saved if any line is invalid. */
    List<Book> read(byte[] body, Charset charset) {
        List<CSVRecord> records = parse(decode(body, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            boolean blank = record.stream().anyMatch(String::isBlank);
            if (record.size() < IMPORT_HEADER.size() || record.size() == IMPORT_HEADER.size() && blank) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "Record " + record.getRecordNumber() + " has a missing or blank value");
            }
            if (record.size() > IMPORT_HEADER.size()) {
                throw badRequest("Record " + record.getRecordNumber() + " has too many values");
            }
            // Same rules as for POST /books.
            var book = new BookController.NewBook(record.get(0), record.get(1));
            if (!validator.validate(book).isEmpty()) {
                throw badRequest("Record " + record.getRecordNumber() + " has an overlong value");
            }
            books.add(new Book(book.title(), book.author()));
        }
        return books;
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset);
        }
    }

    private static List<CSVRecord> parse(String text) {
        try {
            // RFC4180 keeps empty lines, so they are rejected rather than silently skipped.
            return CSVFormat.RFC4180.parse(new StringReader(text)).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
