package library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Reads and writes books as CSV. */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    record Row(String title, String author) {
    }

    private BookCsv() {
    }

    static String write(List<Book> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Parses and validates the whole document, so that nothing is imported if any line is invalid. */
    static List<Row> read(String csv) {
        var format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
        try (var parser = CSVParser.parse(new StringReader(csv), format)) {
            if (!parser.getHeaderNames().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be: title,author");
            }
            var rows = new ArrayList<Row>();
            for (CSVRecord record : parser) {
                if (!record.isConsistent()) {
                    throw badRequest("Record " + record.getRecordNumber() + ": expected 2 values");
                }
                var row = new Row(record.get(0), record.get(1));
                if (!isValid(row.title()) || !isValid(row.author())) {
                    throw badRequest("Record " + record.getRecordNumber() + ": blank or too long title or author");
                }
                rows.add(row);
            }
            return rows;
        } catch (IOException | UncheckedIOException | IllegalArgumentException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static boolean isValid(String value) {
        return !value.isBlank() && value.length() <= 255;
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
