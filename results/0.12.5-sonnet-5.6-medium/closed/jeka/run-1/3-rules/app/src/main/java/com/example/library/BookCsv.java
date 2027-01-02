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
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Conversion between books and their CSV representation, encoded in UTF-8. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    record Row(String title, String author) {
    }

    private BookCsv() {
    }

    static byte[] write(List<Book> books) {
        StringWriter out = new StringWriter();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader("id", "title", "author", "available").get();
        try (CSVPrinter printer = new CSVPrinter(out, format)) {
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses the whole content, so that nothing is returned if any line is invalid. */
    static List<Row> read(byte[] content) {
        try (CSVParser parser = CSVParser.parse(new StringReader(decode(content)), CSVFormat.DEFAULT)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be: title,author");
            }
            List<Row> rows = new ArrayList<>();
            while (records.hasNext()) {
                CSVRecord record = records.next();
                if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
                    throw error(HttpStatus.UNPROCESSABLE_CONTENT,
                            "Record " + record.getRecordNumber() + " must have a title and an author");
                }
                if (record.size() > 2) {
                    throw badRequest("Record " + record.getRecordNumber() + " has too many values");
                }
                rows.add(new Row(record.get(0), record.get(1)));
            }
            return rows;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static String decode(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheet tools often prepend a byte order mark
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The content must be encoded in UTF-8");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return error(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException error(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
