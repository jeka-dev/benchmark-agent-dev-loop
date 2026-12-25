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
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** CSV representation of books. */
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

    /** Parses and validates the whole file, so that nothing is imported if any line is invalid. */
    static List<BookController.NewBook> read(byte[] csv) {
        List<CSVRecord> records;
        try (var parser = CSVFormat.RFC4180.parse(new StringReader(decode(csv)))) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
        if (records.isEmpty()) {
            throw missingValue("The file is empty");
        }
        if (!records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }

        var books = new ArrayList<BookController.NewBook>();
        for (CSVRecord record : records.subList(1, records.size())) {
            if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
                throw missingValue("Missing or blank value in record " + record.getRecordNumber());
            }
            if (record.size() > 2 || record.get(0).length() > 255 || record.get(1).length() > 255) {
                throw badRequest("Invalid book in record " + record.getRecordNumber());
            }
            books.add(new BookController.NewBook(record.get(0), record.get(1)));
        }
        return books;
    }

    private static String decode(byte[] csv) {
        try {
            // A new decoder reports invalid input instead of silently replacing it.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheet programs often prefix UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static ResponseStatusException missingValue(String message) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
