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
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        var out = new StringWriter();
        var format = CSVFormat.RFC4180.builder().setHeader("id", "title", "author", "available").get();
        try (var printer = new CSVPrinter(out, format)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses the whole file, so that an invalid line rejects it before anything is saved. */
    static List<CreateBookRequest> read(byte[] body, Charset charset) {
        try (var parser = CSVParser.parse(new StringReader(decode(body, charset)), CSVFormat.RFC4180)) {
            var records = parser.iterator();
            if (!records.hasNext()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The body is empty");
            }
            if (!records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            var books = new ArrayList<CreateBookRequest>();
            while (records.hasNext()) {
                books.add(toBook(records.next()));
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static CreateBookRequest toBook(CSVRecord record) {
        if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Record " + record.getRecordNumber() + " must have a title and an author");
        }
        if (record.size() > 2) {
            throw badRequest("Record " + record.getRecordNumber() + " has more than two values");
        }
        return new CreateBookRequest(record.get(0), record.get(1));
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // A new decoder reports invalid input instead of silently replacing it.
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset.name());
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
