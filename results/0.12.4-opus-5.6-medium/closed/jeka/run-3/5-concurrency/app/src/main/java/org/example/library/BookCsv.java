package org.example.library;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Converts books to and from CSV (RFC 4180). */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255; // default length of the database columns
    private static final char BYTE_ORDER_MARK = '\uFEFF';

    private BookCsv() {
    }

    static String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Reads all the books, or fails if any line is invalid. */
    static List<Book> read(byte[] csv, Charset charset) {
        // A decoder, unlike a charset, makes the reader fail on malformed bytes instead of replacing them.
        try (PushbackReader reader = new PushbackReader(
                new InputStreamReader(new ByteArrayInputStream(csv), charset.newDecoder()))) {
            skipByteOrderMark(reader);
            try (CSVParser parser = CSVParser.parse(reader, CSVFormat.DEFAULT)) {
                return readBooks(parser);
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
    }

    private static List<Book> readBooks(CSVParser parser) {
        List<Book> books = new ArrayList<>();
        boolean header = true;
        for (CSVRecord line : parser) {
            if (header) {
                if (!line.toList().equals(IMPORT_HEADER)) {
                    break;
                }
                header = false;
            } else {
                books.add(readBook(line));
            }
        }
        if (header) {
            throw new InvalidCsvException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        return books;
    }

    private static Book readBook(CSVRecord line) {
        String record = "Record " + line.getRecordNumber() + ": ";
        for (int i = 0; i < IMPORT_HEADER.size(); i++) {
            if (i >= line.size() || line.get(i).isBlank()) {
                throw new MissingValueException(record + IMPORT_HEADER.get(i) + " is missing or blank");
            }
        }
        if (line.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(record + "expected " + IMPORT_HEADER.size() + " values but got " + line.size());
        }
        for (int i = 0; i < line.size(); i++) {
            if (line.get(i).length() > MAX_LENGTH) {
                throw new InvalidCsvException(
                        record + IMPORT_HEADER.get(i) + " is longer than " + MAX_LENGTH + " characters");
            }
        }
        return new Book(line.get(0), line.get(1));
    }

    /** Spreadsheets often start UTF-8 files with this mark. */
    private static void skipByteOrderMark(PushbackReader reader) throws IOException {
        int first = reader.read();
        if (first != -1 && first != BYTE_ORDER_MARK) {
            reader.unread(first);
        }
    }
}
