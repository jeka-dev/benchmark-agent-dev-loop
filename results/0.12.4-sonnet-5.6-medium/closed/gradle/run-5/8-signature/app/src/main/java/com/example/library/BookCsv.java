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
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    /** Blank lines are kept, so that they are rejected like any other line without a title and author. */
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.RFC4180.builder().setIgnoreEmptyLines(false).get();

    private BookCsv() {
    }

    static byte[] write(List<Book> books) {
        StringBuilder out = new StringBuilder();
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

    /** Parses the whole file before returning, so that an invalid line means nothing is imported. */
    static List<Book> read(byte[] csv) {
        try (CSVParser parser = CSVParser.parse(new StringReader(decode(csv)), IMPORT_FORMAT)) {
            var records = parser.iterator();
            if (!records.hasNext()) {
                throw missingValue("The file is empty");
            }
            if (!records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            List<Book> books = new ArrayList<>();
            ResponseStatusException invalid = null;
            while (records.hasNext()) {
                CSVRecord record = records.next();
                // Record 1 is the header. A quoted value may span lines, so count records rather than lines.
                String where = "Record " + record.getRecordNumber();
                if (record.size() < IMPORT_HEADER.size() || record.stream().limit(2).anyMatch(String::isBlank)) {
                    // A missing or blank value takes precedence over other faults, wherever it is in the file.
                    throw missingValue(where + " has a missing or blank title or author");
                }
                if (record.size() > IMPORT_HEADER.size()
                        || record.stream().anyMatch(value -> value.length() > 255)) {
                    invalid = badRequest(where + " must have two values of at most 255 characters");
                }
                books.add(new Book(record.get(0), record.get(1)));
            }
            if (invalid != null) {
                throw invalid;
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static String decode(byte[] csv) {
        if (csv == null) {
            return "";
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file must be UTF-8");
        }
    }

    private static ResponseStatusException missingValue(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
