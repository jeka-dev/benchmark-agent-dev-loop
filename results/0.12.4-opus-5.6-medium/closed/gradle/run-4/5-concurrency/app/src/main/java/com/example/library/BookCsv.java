package com.example.library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Parses the whole document, rejecting it if any record is not a valid book. */
    public List<BookRequest> read(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be title,author");
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord line : records.subList(1, records.size())) {
            books.add(toBook(line));
        }
        return books;
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheet applications commonly prefix UTF-8 files with a byte order mark.
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private BookRequest toBook(CSVRecord line) {
        String record = "Record " + line.getRecordNumber();
        if (line.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(record + " has more than 2 values");
        }
        // A value absent from a short line is null, hence reported as missing.
        BookRequest book = new BookRequest(line.get(0), line.size() > 1 ? line.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        for (ConstraintViolation<BookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new UnprocessableContentException(describe(record, violation));
            }
        }
        for (ConstraintViolation<BookRequest> violation : violations) {
            throw new BadRequestException(describe(record, violation));
        }
        return book;
    }

    private static String describe(String record, ConstraintViolation<BookRequest> violation) {
        return record + ": " + violation.getPropertyPath() + " " + violation.getMessage();
    }
}
