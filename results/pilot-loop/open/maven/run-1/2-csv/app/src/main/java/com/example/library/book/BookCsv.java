package com.example.library.book;

import com.example.library.error.BadRequestException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from UTF-8 CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public List<BookRequest> read(byte[] csv) {
        List<CSVRecord> records = parse(decode(csv));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    private static String decode(byte[] csv) {
        try {
            // Unlike new String(...), a new decoder rejects malformed input instead of replacing it.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheets commonly start UTF-8 files with a byte order mark.
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The CSV is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private BookRequest toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw invalid(record, "expected " + IMPORT_HEADER.size() + " values but found " + record.size());
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        String violations = validator.validate(book).stream()
                .map(BookCsv::describe)
                .sorted()
                .collect(Collectors.joining(", "));
        if (!violations.isEmpty()) {
            throw invalid(record, violations);
        }
        return book;
    }

    private static String describe(ConstraintViolation<BookRequest> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

    /** The record number counts the header but not empty lines. */
    private static BadRequestException invalid(CSVRecord record, String reason) {
        return new BadRequestException("Record " + record.getRecordNumber() + ": " + reason);
    }
}
