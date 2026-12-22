package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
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

    /** Applies the same rules to each line as to a book created through JSON. */
    public List<CreateBookRequest> read(String csv) {
        // Spreadsheets commonly start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVFormat.DEFAULT.parse(new StringReader(content))) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
            }
            List<CreateBookRequest> books = new ArrayList<>();
            while (records.hasNext()) {
                books.add(toBook(records.next(), parser.getCurrentLineNumber()));
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private CreateBookRequest toBook(CSVRecord record, long line) {
        if (record.size() != IMPORT_HEADER.size()) {
            String message = "Line %d: expected %d values but found %d"
                    .formatted(line, IMPORT_HEADER.size(), record.size());
            throw record.size() < IMPORT_HEADER.size()
                    ? new MissingValueException(message)
                    : new BadRequestException(message);
        }
        CreateBookRequest book = new CreateBookRequest(record.get(0), record.get(1));
        var violations = validator.validate(book);
        if (!violations.isEmpty()) {
            String message = "Line %d: %s".formatted(line, describe(violations));
            boolean missingValue = violations.stream()
                    .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
            throw missingValue ? new MissingValueException(message) : new BadRequestException(message);
        }
        return book;
    }

    private static String describe(Iterable<ConstraintViolation<CreateBookRequest>> violations) {
        List<String> messages = new ArrayList<>();
        violations.forEach(v -> messages.add(v.getPropertyPath() + " " + v.getMessage()));
        return messages.stream().sorted().collect(Collectors.joining(", "));
    }
}
