package com.example.library;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_CONTENT;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.server.ResponseStatusException;

/** Reads and writes books as CSV. */
final class BookCsv {

    record Row(String title, String author) {
    }

    // An empty line is a line with a blank title and author, so it must not be skipped.
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private BookCsv() {
    }

    static byte[] write(List<BookResponse> books) {
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Parses the whole file, rejecting all of it if any part is invalid: with a 422 if a value is missing or blank,
     * and with a 400 if the file is not the expected CSV.
     */
    static List<Row> read(byte[] body) {
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty()) {
            throw missing("The file is empty");
        }
        if (!records.getFirst().toList().equals(List.of("title", "author"))) {
            throw invalid("The first line must be title,author");
        }
        return records.stream().skip(1).map(BookCsv::toRow).toList();
    }

    private static String decode(byte[] body) {
        if (body == null) {
            return "";
        }
        try {
            // A new decoder reports malformed input instead of replacing it.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw invalid("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (var parser = CSVParser.parse(text, IMPORT_FORMAT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw invalid("Malformed CSV");
        }
    }

    private static Row toRow(CSVRecord record) {
        if (record.size() > 2) {
            throw invalid("Record " + record.getRecordNumber() + " has too many values");
        }
        if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
            throw missing("Record " + record.getRecordNumber() + " needs a title and an author");
        }
        return new Row(record.get(0), record.get(1));
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(BAD_REQUEST, reason);
    }

    private static ResponseStatusException missing(String reason) {
        return new ResponseStatusException(UNPROCESSABLE_CONTENT, reason);
    }
}
