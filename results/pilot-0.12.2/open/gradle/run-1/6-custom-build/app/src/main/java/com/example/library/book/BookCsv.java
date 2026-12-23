package com.example.library.book;

import com.example.library.error.BadRequestException;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Converts books to and from CSV. */
final class BookCsv {

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .get();

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Checks the structure of the CSV only; the values, null when missing, still have to be validated. */
    static List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            if (record.size() > IMPORT_HEADER.size()) {
                throw new BadRequestException("Book %d: expected %d values but found %d"
                        .formatted(books.size() + 1, IMPORT_HEADER.size(), record.size()));
            }
            String author = record.size() > 1 ? record.get(1) : null;
            books.add(new BookRequest(record.get(0), author));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets commonly start UTF-8 files with a byte order mark.
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(content))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }
}
