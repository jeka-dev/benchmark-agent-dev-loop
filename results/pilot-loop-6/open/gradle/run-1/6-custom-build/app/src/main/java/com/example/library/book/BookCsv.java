package com.example.library.book;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.example.library.error.InvalidCsvException;
import com.example.library.error.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV (RFC 4180). */
@Component
class BookCsv {

    private static final List<String> EXPORT_HEADER = List.of("id", "title", "author", "available");
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord(EXPORT_HEADER);
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads the books to create, applying the same rules as for a single book creation.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException if anything else in the document is invalid
     */
    List<CreateBookRequest> read(String csv) {
        // Spreadsheets commonly start UTF-8 files with a byte order mark.
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        List<CSVRecord> records = parse(content);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<CreateBookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVFormat.DEFAULT.parse(new StringReader(csv))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
    }

    private CreateBookRequest toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Record %d: expected %d values but found %d"
                    .formatted(record.getRecordNumber(), IMPORT_HEADER.size(), record.size()));
        }
        // A line that is too short has no author: it is a missing value like any other.
        String author = record.size() > 1 ? record.get(1) : null;
        CreateBookRequest book = new CreateBookRequest(record.get(0), author);

        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(book);
        for (ConstraintViolation<CreateBookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(describe(record, violation));
            }
        }
        for (ConstraintViolation<CreateBookRequest> violation : violations) {
            throw new InvalidCsvException(describe(record, violation));
        }
        return book;
    }

    private static String describe(CSVRecord record, ConstraintViolation<?> violation) {
        return "Record %d: %s %s"
                .formatted(record.getRecordNumber(), violation.getPropertyPath(), violation.getMessage());
    }
}
