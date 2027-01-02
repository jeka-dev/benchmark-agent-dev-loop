package org.example.library;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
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

/** Converts books to and from CSV (RFC 4180). */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final char BYTE_ORDER_MARK = '\uFEFF';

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

    /**
     * Reads all the books, or fails if any line is invalid. Empty lines are ignored.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException if the content is otherwise not a valid list of books
     */
    public List<BookRequest> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(content, charset);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be 'title,author'");
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(byte[] content, Charset charset) {
        // A decoder, unlike a charset, makes the reader fail on malformed input instead of replacing it
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(content), charset.newDecoder());
                StringWriter writer = new StringWriter()) {
            reader.transferTo(writer);
            String text = writer.toString();
            if (!text.isEmpty() && text.charAt(0) == BYTE_ORDER_MARK) { // written by Excel
                text = text.substring(1);
            }
            try (CSVParser parser = CSVParser.parse(text, CSVFormat.DEFAULT)) {
                return parser.getRecords();
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
    }

    private BookRequest toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Record %d: expected %d values but found %d"
                    .formatted(record.getRecordNumber(), IMPORT_HEADER.size(), record.size()));
        }
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        // Missing values first, as a value can be both blank and too long
        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(describe(record, violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException(describe(record, violation));
        });
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(CSVRecord record, ConstraintViolation<?> violation) {
        return "Record %d: %s %s"
                .formatted(record.getRecordNumber(), violation.getPropertyPath(), violation.getMessage());
    }
}
