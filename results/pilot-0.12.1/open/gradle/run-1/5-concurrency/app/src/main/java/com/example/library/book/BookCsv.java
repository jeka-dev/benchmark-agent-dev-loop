package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from UTF-8 encoded CSV. */
@Component
public class BookCsv {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Reads all the books, or fails if any line is invalid: with a {@link MissingValueException} for a missing or
     * blank value, with a {@link BadRequestException} otherwise.
     */
    public List<CreateBookRequest> read(byte[] content) {
        List<CSVRecord> records = parse(decode(content));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<CreateBookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private CreateBookRequest toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record %d: expected %d values but found %d"
                    .formatted(record.getRecordNumber(), IMPORT_HEADER.size(), record.size()));
        }
        // Same rules as for a book created through JSON; a line that is too short has no author.
        CreateBookRequest book = new CreateBookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(book);
        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(describe(record, violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(describe(record, violation));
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

    private static List<CSVRecord> parse(String csv) {
        try (var parser = FORMAT.parse(new StringReader(csv))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException ex) {
            throw new BadRequestException("Malformed CSV", ex);
        }
    }

    private static String decode(byte[] content) {
        try {
            // Unlike new String(...), a new decoder rejects invalid bytes instead of replacing them.
            String csv = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        } catch (CharacterCodingException ex) {
            throw new BadRequestException("The CSV must be encoded in UTF-8", ex);
        }
    }
}
