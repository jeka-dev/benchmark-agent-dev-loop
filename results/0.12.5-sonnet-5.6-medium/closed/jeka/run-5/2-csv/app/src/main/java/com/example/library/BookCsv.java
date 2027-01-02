package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** CSV format of the book export and import. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    // Empty lines are kept, to be rejected as lines with a blank title and author
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private static final CSVFormat EXPORT_FORMAT =
            CSVFormat.DEFAULT.builder().setHeader("id", "title", "author", "available").get();

    record Row(String title, String author) {
    }

    private BookCsv() {
    }

    static String write(List<Book> books) {
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, EXPORT_FORMAT)) {
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses the whole document, so that nothing is imported if any line is invalid. */
    static List<Row> read(String csv) {
        // Spreadsheet applications often start UTF-8 files with a byte order mark
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        try (var parser = IMPORT_FORMAT.parse(new StringReader(content))) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw invalid("The first line must be title,author");
            }
            var rows = new ArrayList<Row>();
            while (records.hasNext()) {
                rows.add(toRow(records.next()));
            }
            return rows;
        } catch (IOException | UncheckedIOException e) {
            throw invalid("Malformed CSV");
        }
    }

    private static Row toRow(CSVRecord record) {
        if (record.size() != 2 || !isValid(record.get(0)) || !isValid(record.get(1))) {
            throw invalid("Invalid record " + record.getRecordNumber());
        }
        return new Row(record.get(0), record.get(1));
    }

    private static boolean isValid(String value) {
        return !value.isBlank() && value.length() <= 255;
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
