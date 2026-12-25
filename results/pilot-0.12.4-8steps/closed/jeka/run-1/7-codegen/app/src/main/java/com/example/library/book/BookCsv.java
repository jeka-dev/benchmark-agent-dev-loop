package com.example.library.book;

import com.example.library.InvalidRequestException;
import com.example.library.MissingValueException;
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
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Converts books to and from CSV. */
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
            throw new UncheckedIOException(e); // can't happen in memory
        }
        return csv.toString();
    }

    /** Returns the books of the specified CSV, or fails if any of them is invalid. */
    List<Book> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private Book toBook(CSVRecord record) {
        // The header is the first record
        String name = "Book " + (record.getRecordNumber() - 1);
        // Same rules as for a book created alone
        CreateBookRequest request = new CreateBookRequest(
                record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(request);
        for (ConstraintViolation<CreateBookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(describe(name, violation));
            }
        }
        if (!violations.isEmpty()) {
            throw new InvalidRequestException(describe(name, violations.iterator().next()));
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidRequestException(
                    name + ": expected " + IMPORT_HEADER.size() + " values but got " + record.size());
        }
        return new Book(request.title(), request.author());
    }

    private static String describe(String name, ConstraintViolation<?> violation) {
        return name + ": " + violation.getPropertyPath() + " " + violation.getMessage();
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private static String decode(byte[] content, Charset charset) {
        try {
            // Unlike new String(...), fails on malformed input instead of altering it
            String csv = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Written by some spreadsheets
            return csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        } catch (CharacterCodingException e) {
            throw new InvalidRequestException("The content is not valid " + charset);
        }
    }
}
