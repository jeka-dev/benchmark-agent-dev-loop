package com.example.library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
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

    /** Parses and validates the whole document; throws if any line is invalid. */
    public List<BookRequest> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(csv, charset);
        if (records.isEmpty() || !isImportHeader(records.getFirst())) {
            throw new InvalidCsvException("The first line must be: title,author");
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(byte[] csv, Charset charset) {
        // A decoder, unlike a charset, makes the reader fail on malformed input instead of replacing it.
        try (var reader = new InputStreamReader(new ByteArrayInputStream(csv), charset.newDecoder());
                CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("The body is not valid " + charset + " CSV", e);
        }
    }

    private static boolean isImportHeader(CSVRecord record) {
        List<String> names = new ArrayList<>(record.toList());
        // Spreadsheets commonly prefix UTF-8 files with a byte order mark.
        if (names.getFirst().startsWith(BYTE_ORDER_MARK)) {
            names.set(0, names.getFirst().substring(1));
        }
        return names.equals(IMPORT_HEADER);
    }

    private BookRequest toBook(CSVRecord record) {
        String line = "Record " + record.getRecordNumber() + ": ";
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);

        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(line + describe(violation));
        });
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(line + "expected 2 values, got " + record.size());
        }
        violations.stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException(line + describe(violation));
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
