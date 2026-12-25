package com.example.library;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.server.ResponseStatusException;

/** Conversion between books and CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private BookCsv() {
    }

    static String write(List<Book> books) {
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Reads an import file. Blank values are returned as they are, for the caller to validate. */
    static List<LibraryController.BookRequest> read(byte[] body, Charset charset) {
        String text = decode(body, charset);
        // Spreadsheet programs often start UTF-8 files with a byte order mark.
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }

        List<CSVRecord> records;
        try (var parser = CSVFormat.RFC4180.parse(new StringReader(text))) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }

        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        return records.stream()
                .skip(1)
                .map(record -> {
                    if (record.size() > IMPORT_HEADER.size()) {
                        throw badRequest("A line has more than a title and an author");
                    }
                    String author = record.size() > 1 ? record.get(1) : null;
                    return new LibraryController.BookRequest(record.get(0), author);
                })
                .toList();
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // Unlike new String(...), this fails on invalid bytes instead of silently replacing them.
            return charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset);
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(BAD_REQUEST, reason);
    }
}
