package org.example.library;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import org.example.library.LibraryController.BookRequest;
import org.example.library.LibraryController.BookResponse;

/** Converts books to and from CSV (RFC 4180). */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // can't happen: written in memory
        }
        return csv.toString();
    }

    /**
     * Reads the books to import, with the same validation rules as the creation of a single book.
     *
     * @throws MissingValueException if a line has a missing or blank value
     * @throws InvalidCsvException if the header or a line is invalid for another reason
     */
    List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets often start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
    }

    private BookRequest toBook(CSVRecord record) {
        String position = "Record " + record.getRecordNumber() + ": ";
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(position + "expected " + IMPORT_HEADER.size() + " values but found "
                    + record.size());
        }
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(position + describe(violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException(position + describe(violation));
        });
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

}
