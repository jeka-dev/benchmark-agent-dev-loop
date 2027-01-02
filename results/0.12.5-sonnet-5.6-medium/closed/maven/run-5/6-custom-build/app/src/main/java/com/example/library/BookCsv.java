package com.example.library;

import java.io.IOException;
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
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    /** Empty lines are kept, so that they are rejected as books with no title or author. */
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private final RequestValidator validator;

    public BookCsv(RequestValidator validator) {
        this.validator = validator;
    }

    public String write(List<BookResponse> books) {
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses and validates the whole file before returning, so a bad line rejects all of it. */
    public List<BookRequest> read(byte[] body) {
        try (var parser = CSVParser.parse(decode(body), IMPORT_FORMAT)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            var books = new ArrayList<BookRequest>();
            ResponseStatusException refusal = null;
            while (records.hasNext()) {
                try {
                    books.add(toBook(records.next()));
                } catch (ResponseStatusException e) {
                    // A blank value on any line wins over other errors on earlier lines.
                    if (e.getStatusCode() == HttpStatus.UNPROCESSABLE_CONTENT) {
                        throw e;
                    }
                    refusal = e;
                }
            }
            if (refusal != null) {
                throw refusal;
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private BookRequest toBook(CSVRecord record) {
        var book = new BookRequest(value(record, 0), value(record, 1));
        validator.check(book);
        if (record.size() > IMPORT_HEADER.size()) {
            throw badRequest("Record " + record.getRecordNumber() + " has too many values");
        }
        return book;
    }

    private static String value(CSVRecord record, int index) {
        return index < record.size() ? record.get(index) : null;
    }

    /** Strict UTF-8 decoding; drops the byte order mark that some spreadsheets add. */
    private static String decode(byte[] body) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body must be UTF-8");
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
