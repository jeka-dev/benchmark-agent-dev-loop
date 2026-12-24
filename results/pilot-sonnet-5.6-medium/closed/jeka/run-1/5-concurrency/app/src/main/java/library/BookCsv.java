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

    static String write(List<BookResponse> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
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
                throw refused(HttpStatus.BAD_REQUEST, "The first line must be: title,author");
            }
            var rows = new ArrayList<Row>();
            ResponseStatusException invalid = null;
            for (CSVRecord record : parser) {
                String line = "Record " + record.getRecordNumber();
                if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
                    throw refused(HttpStatus.UNPROCESSABLE_CONTENT, line + ": missing or blank title or author");
                }
                // Reported after the loop: a missing or blank value on a later line takes precedence
                if (record.size() > 2 || record.get(0).length() > 255 || record.get(1).length() > 255) {
                    invalid = refused(HttpStatus.BAD_REQUEST, line + ": too many values, or value too long");
                }
                rows.add(new Row(record.get(0), record.get(1)));
            }
            if (invalid != null) {
                throw invalid;
            }
            return rows;
        } catch (IOException | UncheckedIOException | IllegalArgumentException e) {
            throw refused(HttpStatus.BAD_REQUEST, "Malformed CSV");
        }
    }

    private static ResponseStatusException refused(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
