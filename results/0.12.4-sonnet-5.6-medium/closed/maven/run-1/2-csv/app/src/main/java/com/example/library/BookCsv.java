package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Conversion between books and CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255;

    private BookCsv() {
    }

    static byte[] write(List<BookResponse> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses the whole document, rejecting it with a 400 if any part of it is invalid. */
    static List<BookRequest> read(byte[] body, Charset charset) {
        List<CSVRecord> records;
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            if (text.startsWith("\uFEFF")) {
                text = text.substring(1);
            }
            records = CSVFormat.RFC4180.parse(new StringReader(text)).getRecords();
        } catch (CharacterCodingException e) {
            throw badRequest("Body is not valid " + charset);
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }

        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("First line must be title,author");
        }

        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            if (record.size() != 2 || !isValid(record.get(0)) || !isValid(record.get(1))) {
                throw badRequest("Invalid book in record " + record.getRecordNumber());
            }
            books.add(new BookRequest(record.get(0), record.get(1)));
        }
        return books;
    }

    private static boolean isValid(String value) {
        return !value.isBlank() && value.length() <= MAX_LENGTH;
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
