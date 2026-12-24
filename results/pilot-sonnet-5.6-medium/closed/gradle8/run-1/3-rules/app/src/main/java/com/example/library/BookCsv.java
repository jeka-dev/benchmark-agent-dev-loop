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
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    // RFC 4180 keeps empty lines, so they are rejected as blank rather than silently skipped.
    private static final CSVFormat FORMAT = CSVFormat.RFC4180;

    public byte[] write(List<Book> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses and validates the whole file, so that nothing is saved if any line is invalid. */
    public List<Book> read(byte[] csv) {
        try (var parser = FORMAT.parse(new StringReader(decode(csv)))) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            var books = new ArrayList<Book>();
            ResponseStatusException invalid = null;
            while (records.hasNext()) {
                CSVRecord record = records.next();
                if (hasMissingValue(record)) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "Missing or blank value in record " + record.getRecordNumber());
                }
                if (record.size() != 2 || record.get(0).length() > 255 || record.get(1).length() > 255) {
                    // Reported only once no later record turns out to have a missing value.
                    invalid = badRequest("Invalid book in record " + record.getRecordNumber());
                } else {
                    books.add(new Book(record.get(0), record.get(1)));
                }
            }
            if (invalid != null) {
                throw invalid;
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static boolean hasMissingValue(CSVRecord record) {
        return record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank();
    }

    private static String decode(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
