package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.example.library.LibraryController.BookRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .get();

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads all the books, applying the same rules as the creation of a single book.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException if anything else is invalid
     */
    public List<BookRequest> read(String csv) {
        // Spreadsheets often start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        List<CSVRecord> records;
        try (CSVParser parser = CSVParser.parse(new StringReader(content), CSVFormat.DEFAULT)) {
            records = parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage());
        }
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord row : records.subList(1, records.size())) {
            books.add(toBook(row));
        }
        return books;
    }

    private BookRequest toBook(CSVRecord row) {
        long bookNumber = row.getRecordNumber() - 1; // the header is the first record
        if (row.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException("Book %d: %s is missing"
                    .formatted(bookNumber, IMPORT_HEADER.get(row.size())));
        }
        if (row.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Book %d: expected %d values but found %d"
                    .formatted(bookNumber, IMPORT_HEADER.size(), row.size()));
        }
        BookRequest book = new BookRequest(row.get(0), row.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(describe(bookNumber, violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException(describe(bookNumber, violation));
        });
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(long bookNumber, ConstraintViolation<?> violation) {
        return "Book %d: %s %s".formatted(bookNumber, violation.getPropertyPath(), violation.getMessage());
    }

}
