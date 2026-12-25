package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    // Empty lines are kept, so that they are rejected as lines with a blank title and author.
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setIgnoreEmptyLines(false)
            .get();

    byte[] write(List<Book> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Returns the books described by the file, or refuses the whole file if any part of it is invalid. */
    List<Book> read(byte[] body) {
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty()) {
            throw missingValue("The file is empty");
        }
        if (!records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // As for JSON requests, a missing or blank value takes precedence over other errors.
        lines.stream().filter(BookCsv::lacksValue).findFirst().ifPresent(line -> {
            throw missingValue("Record " + line.getRecordNumber() + " needs a title and an author");
        });
        return lines.stream().map(BookCsv::toBook).toList();
    }

    private static String decode(byte[] body) {
        try {
            // A new decoder reports malformed input instead of silently replacing it.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try {
            return IMPORT_FORMAT.parse(new StringReader(text)).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("The file is not valid CSV");
        }
    }

    private static boolean lacksValue(CSVRecord record) {
        return record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank();
    }

    // Same length limit as for POST /books.
    private static Book toBook(CSVRecord record) {
        if (record.size() != 2 || record.get(0).length() > 255 || record.get(1).length() > 255) {
            throw badRequest("Record " + record.getRecordNumber() + " has extra or overlong values");
        }
        return new Book(record.get(0), record.get(1));
    }

    private static ResponseStatusException missingValue(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
