package com.example.library.book;

import com.example.library.InvalidCsvException;
import com.example.library.MissingValueException;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV (RFC 4180: comma separated, CRLF line endings). */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    List<CreateBookRequest> read(String content) {
        List<CSVRecord> records = parse(content);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(this::toRequest).toList();
    }

    private static List<CSVRecord> parse(String content) {
        // Spreadsheet applications commonly prepend a byte order mark to UTF-8 files.
        String csv = content.startsWith(BYTE_ORDER_MARK) ? content.substring(1) : content;
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
    }

    private CreateBookRequest toRequest(CSVRecord record) {
        String line = "Record " + record.getRecordNumber();
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(line + " has too many values");
        }
        if (record.size() < IMPORT_HEADER.size() || record.stream().anyMatch(String::isBlank)) {
            throw new MissingValueException(line + " must have a title and an author");
        }
        CreateBookRequest request = new CreateBookRequest(record.get(0), record.get(1));
        if (!validator.validate(request).isEmpty()) {
            throw new InvalidCsvException(line + " has an invalid title or author");
        }
        return request;
    }
}
