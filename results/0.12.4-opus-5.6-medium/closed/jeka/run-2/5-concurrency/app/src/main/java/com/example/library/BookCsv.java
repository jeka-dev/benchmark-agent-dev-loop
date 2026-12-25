package com.example.library;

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

    /** Reads all the books, or fails if any of them is invalid: {@link MissingValueException} or {@link BadRequestException}. */
    public List<BookRequest> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: title,author");
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private BookRequest toBook(CSVRecord record) {
        // The header is the record 1
        String position = "Book " + (record.getRecordNumber() - 1) + ": ";
        if (record.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException(position + "author is missing");
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(position + "expected 2 values but found " + record.size());
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        // A missing value prevails over the other violations, as for the JSON requests
        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(position + describe(violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(position + describe(violation));
        });
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private static String decode(byte[] content, Charset charset) {
        try {
            String csv = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheets often write a byte order mark at the start of UTF-8 files
            return csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The content is not valid " + charset);
        }
    }
}
