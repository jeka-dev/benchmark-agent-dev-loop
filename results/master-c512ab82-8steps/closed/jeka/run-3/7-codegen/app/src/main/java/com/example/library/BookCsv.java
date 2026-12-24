package com.example.library;

import com.example.library.BookController.BookRequest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringWriter;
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

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /**
     * Reads the books of a CSV document whose first line is 'title,author'. Values are not validated, and null if missing.
     *
     * @throws InvalidCsvException if the document can't be decoded or doesn't have the expected columns
     */
    static List<BookRequest> read(byte[] csv, Charset charset) {
        List<BookRequest> books = new ArrayList<>();
        // A decoder, unlike a charset, makes the reader fail on malformed input rather than alter it
        try (var reader = new InputStreamReader(new ByteArrayInputStream(csv), charset.newDecoder());
                CSVParser parser = FORMAT.parse(reader)) {
            boolean header = true;
            for (CSVRecord line : parser) {
                if (header) {
                    checkHeader(line);
                    header = false;
                } else if (line.size() > IMPORT_HEADER.size()) {
                    throw new InvalidCsvException("Record " + line.getRecordNumber() + ": expected "
                            + IMPORT_HEADER.size() + " values but found " + line.size());
                } else {
                    books.add(new BookRequest(line.get(0), line.size() > 1 ? line.get(1) : null));
                }
            }
            if (header) {
                throw invalidHeader();
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("The body is not valid " + charset + " CSV");
        }
        return books;
    }

    private static void checkHeader(CSVRecord line) {
        List<String> names = new ArrayList<>(line.toList());
        // Spreadsheets often start UTF-8 files with this mark
        if (names.getFirst().startsWith(BYTE_ORDER_MARK)) {
            names.set(0, names.getFirst().substring(BYTE_ORDER_MARK.length()));
        }
        if (!names.equals(IMPORT_HEADER)) {
            throw invalidHeader();
        }
    }

    private static InvalidCsvException invalidHeader() {
        return new InvalidCsvException("The first line must be '" + String.join(",", IMPORT_HEADER) + "'");
    }

    static final class InvalidCsvException extends RuntimeException {

        InvalidCsvException(String message) {
            super(message);
        }
    }
}
