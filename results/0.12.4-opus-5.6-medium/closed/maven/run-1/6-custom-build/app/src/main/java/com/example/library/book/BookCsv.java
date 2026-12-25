package com.example.library.book;

import com.example.library.BadRequestException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /** RFC 4180, skipping empty lines when reading. */
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;

    private BookCsv() {
    }

    static byte[] write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Reads the books to import, without validating their values: a missing one is null. */
    static List<BookRequest> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(csv, charset);
        if (records.isEmpty() || !IMPORT_HEADER.equals(header(records.getFirst()))) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord row : records.subList(1, records.size())) {
            if (row.size() > IMPORT_HEADER.size()) {
                throw new BadRequestException("Record %d must have %d values but has %d"
                        .formatted(row.getRecordNumber(), IMPORT_HEADER.size(), row.size()));
            }
            books.add(new BookRequest(row.get(0), row.size() > 1 ? row.get(1) : null));
        }
        return books;
    }

    private static List<CSVRecord> parse(byte[] csv, Charset charset) {
        // A decoder, unlike a charset, reports malformed input instead of silently replacing it.
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(csv), charset.newDecoder());
                var parser = FORMAT.parse(reader)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    /** Spreadsheets commonly start UTF-8 files with a byte order mark, which is not part of the header. */
    private static List<String> header(CSVRecord row) {
        List<String> names = new ArrayList<>(row.toList());
        if (names.getFirst().startsWith(BYTE_ORDER_MARK)) {
            names.set(0, names.getFirst().substring(BYTE_ORDER_MARK.length()));
        }
        return names;
    }
}
