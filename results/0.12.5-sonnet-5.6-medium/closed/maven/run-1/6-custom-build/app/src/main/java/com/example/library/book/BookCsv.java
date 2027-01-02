package com.example.library.book;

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

    private static final int MAX_LENGTH = 255;

    byte[] write(List<Book> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses the whole file, so that one bad line rejects it before anything is saved. */
    List<Book> read(byte[] body) {
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty()) {
            throw missingValue("The file is empty");
        }
        if (!List.of("title", "author").equals(records.getFirst().toList())) {
            throw badRequest("The first line must be: title,author");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // A missing or blank value (422) takes precedence over any other fault in the file (400)
        lines.forEach(BookCsv::requireValues);
        return lines.stream().map(BookCsv::toBook).toList();
    }

    private static String decode(byte[] body) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(text))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("The file is not valid CSV");
        }
    }

    private static void requireValues(CSVRecord record) {
        if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
            throw missingValue("Record " + record.getRecordNumber() + " has a missing or blank title or author");
        }
    }

    private static Book toBook(CSVRecord record) {
        if (record.size() > 2) {
            throw badRequest("Record " + record.getRecordNumber() + " has more than two values");
        }
        if (record.get(0).length() > MAX_LENGTH || record.get(1).length() > MAX_LENGTH) {
            throw badRequest("Record " + record.getRecordNumber()
                    + " has a value longer than " + MAX_LENGTH + " characters");
        }
        return new Book(record.get(0), record.get(1));
    }

    private static ResponseStatusException missingValue(String detail) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, detail);
    }

    private static ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
