package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.UnprocessableContentException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Converts books to and from CSV (RFC 4180). */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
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

    /** Reads all the books, or fails if any line is invalid. */
    List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets commonly start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private BookRequest toBook(CSVRecord record) {
        // Record numbers include the header, as the line numbers of a file without multi-line values
        String location = "Record " + record.getRecordNumber() + ": ";
        BookRequest book = new BookRequest(valueAt(record, 0), valueAt(record, 1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        for (ConstraintViolation<BookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new UnprocessableContentException(location + describe(violation));
            }
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(location + "expected " + IMPORT_HEADER.size() + " values, found "
                    + record.size());
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(location + describe(violations.iterator().next()));
        }
        return book;
    }

    private static String valueAt(CSVRecord record, int index) {
        return index < record.size() ? record.get(index) : null;
    }

    private static String describe(ConstraintViolation<BookRequest> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

}
