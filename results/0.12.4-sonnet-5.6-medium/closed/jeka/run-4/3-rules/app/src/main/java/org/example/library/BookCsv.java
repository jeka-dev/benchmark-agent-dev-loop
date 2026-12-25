package org.example.library;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255;

    private BookCsv() {
    }

    static String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads the books of a CSV document, decoded as UTF-8 if no charset is given.
     * Throws a 422 error if a title or an author is missing or blank, and a 400 error if the document is invalid
     * in another way.
     */
    static List<Book> read(byte[] body, Charset charset) {
        String text = decode(body, charset == null ? StandardCharsets.UTF_8 : charset);
        List<CSVRecord> records = parse(text);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be title,author");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // Checked first on all lines: as for JSON requests, a missing value prevails over the other errors
        for (CSVRecord line : lines) {
            if (isBlank(line, 0) || isBlank(line, 1)) {
                throw error(HttpStatus.UNPROCESSABLE_CONTENT, "Missing title or author" + at(line));
            }
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord line : lines) {
            if (line.size() != IMPORT_HEADER.size()
                    || line.get(0).length() > MAX_LENGTH || line.get(1).length() > MAX_LENGTH) {
                throw badRequest("Invalid record" + at(line));
            }
            books.add(new Book(line.get(0), line.get(1)));
        }
        return books;
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // Unlike new String(), the decoder fails on malformed input instead of replacing it
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset);
        }
    }

    private static List<CSVRecord> parse(String text) {
        // Empty lines are kept, to be rejected as lines without title nor author
        CSVFormat format = CSVFormat.RFC4180.builder().setIgnoreEmptyLines(false).get();
        try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static boolean isBlank(CSVRecord line, int column) {
        return column >= line.size() || line.get(column).isBlank();
    }

    private static String at(CSVRecord line) {
        return " in record " + line.getRecordNumber();
    }

    private static ResponseStatusException badRequest(String reason) {
        return error(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException error(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
