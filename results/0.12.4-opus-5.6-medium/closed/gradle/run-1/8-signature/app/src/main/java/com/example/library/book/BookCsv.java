package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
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
class BookCsv {

    private static final String[] EXPORT_HEADER = {"id", "title", "author", "available"};
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader(EXPORT_HEADER).get();
        try (CSVPrinter printer = new CSVPrinter(csv, format)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Reads every book, or throws if any part of the file is invalid. */
    List<CreateBookRequest> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<CreateBookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static String decode(byte[] content, Charset charset) {
        try {
            // Unlike new String(...), a new decoder reports invalid bytes instead of replacing them.
            String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The content is not valid " + charset);
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (CSVParser parser = CSVParser.parse(text, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private CreateBookRequest toBook(CSVRecord record) {
        // The header is record 1, so the first book is record 2.
        long number = record.getRecordNumber();
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record %d must have %d values but has %d"
                    .formatted(number, IMPORT_HEADER.size(), record.size()));
        }
        CreateBookRequest book = new CreateBookRequest(valueAt(record, 0), valueAt(record, 1));
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(book);
        for (ConstraintViolation<CreateBookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(describe(number, violation));
            }
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(describe(number, violations.iterator().next()));
        }
        return book;
    }

    private static String valueAt(CSVRecord record, int index) {
        return index < record.size() ? record.get(index) : null;
    }

    private static String describe(long number, ConstraintViolation<CreateBookRequest> violation) {
        return "Record %d: %s %s".formatted(number, violation.getPropertyPath(), violation.getMessage());
    }
}
