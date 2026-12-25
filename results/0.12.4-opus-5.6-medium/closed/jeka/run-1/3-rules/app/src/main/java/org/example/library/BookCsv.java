package org.example.library;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Reads and writes books as CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /** A line to import, whose values are not validated yet. */
    record Line(long number, String title, String author) {
    }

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

    static List<Line> read(Reader csv) {
        List<Line> lines = new ArrayList<>();
        boolean headerRead = false;
        try (CSVParser parser = CSVFormat.DEFAULT.parse(csv)) {
            for (CSVRecord record : parser) {
                if (!headerRead) {
                    checkHeader(record);
                    headerRead = true;
                } else if (record.size() < IMPORT_HEADER.size()) {
                    throw new MissingValueException("Line " + parser.getCurrentLineNumber() + ": expected 2 values");
                } else if (record.size() > IMPORT_HEADER.size()) {
                    throw new InvalidCsvException("Line " + parser.getCurrentLineNumber() + ": expected 2 values");
                } else {
                    lines.add(new Line(parser.getCurrentLineNumber(), record.get(0), record.get(1)));
                }
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
        if (!headerRead) {
            throw new InvalidCsvException("The CSV is empty");
        }
        return lines;
    }

    private static void checkHeader(CSVRecord record) {
        List<String> header = new ArrayList<>(record.toList());
        // Spreadsheets often start UTF-8 files with a byte order mark
        if (header.getFirst().startsWith(BYTE_ORDER_MARK)) {
            header.set(0, header.getFirst().substring(1));
        }
        if (!header.equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be 'title,author'");
        }
    }
}
