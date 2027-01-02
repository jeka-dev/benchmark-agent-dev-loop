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
        if (records.isEmpty() || !List.of("title", "author").equals(records.getFirst().toList())) {
            throw badRequest("The first line must be: title,author");
        }
        return records.stream().skip(1).map(BookCsv::toBook).toList();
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

    private static Book toBook(CSVRecord record) {
        if (record.size() != 2 || !isValid(record.get(0)) || !isValid(record.get(1))) {
            throw badRequest("Record " + record.getRecordNumber()
                    + " needs a title and an author, each non-blank and at most " + MAX_LENGTH + " characters");
        }
        return new Book(record.get(0), record.get(1));
    }

    private static boolean isValid(String value) {
        return !value.isBlank() && value.length() <= MAX_LENGTH;
    }

    private static ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
