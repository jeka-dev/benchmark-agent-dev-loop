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

/** Converts books to and from UTF-8 CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private BookCsv() {
    }

    static byte[] write(List<Book> books) {
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses the whole file before returning, so one bad line rejects all of it. */
    static List<Book> read(byte[] csv) {
        List<CSVRecord> records = parse(decode(csv));
        if (records.isEmpty()) {
            throw missing("The file is empty");
        }
        if (!records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("First line must be title,author");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // Checked on every line first: a missing or blank value outranks any other fault.
        for (CSVRecord record : lines) {
            if (record.size() < IMPORT_HEADER.size() || record.get(0).isBlank() || record.get(1).isBlank()) {
                throw missing("Missing or blank value in record " + record.getRecordNumber());
            }
        }
        var books = new ArrayList<Book>();
        for (CSVRecord record : lines) {
            if (record.size() != IMPORT_HEADER.size() || isTooLong(record.get(0)) || isTooLong(record.get(1))) {
                throw badRequest("Invalid book in record " + record.getRecordNumber());
            }
            books.add(new Book(record.get(0), record.get(1)));
        }
        return books;
    }

    private static boolean isTooLong(String value) {
        return value.length() > 255;
    }

    private static String decode(byte[] csv) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("Body is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (var parser = CSVParser.parse(new StringReader(text), CSVFormat.RFC4180)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

private static ResponseStatusException missing(String reason) {
    return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
}

private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
