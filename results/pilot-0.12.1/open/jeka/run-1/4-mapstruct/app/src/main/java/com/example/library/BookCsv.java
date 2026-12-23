package com.example.library;

import com.example.library.BookController.BookRequest;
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

/** Reads and writes books as CSV (RFC 4180). */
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

    /**
     * Reads all the books, applying the same rules as for the creation of a single book.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException if anything else is invalid
     */
    List<Book> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(decode(csv, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    private Book toBook(CSVRecord record) {
        // The header is the first record
        String location = "Book " + (record.getRecordNumber() - 1) + " of the file: ";
        if (record.size() != IMPORT_HEADER.size()) {
            String message = location + "expected " + IMPORT_HEADER.size() + " values but got " + record.size();
            throw record.size() < IMPORT_HEADER.size()
                    ? new MissingValueException(message) : new InvalidCsvException(message);
        }
        BookRequest request = new BookRequest(record.get(0), record.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        for (ConstraintViolation<BookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(location + describe(violation));
            }
        }
        for (ConstraintViolation<BookRequest> violation : violations) {
            throw new InvalidCsvException(location + describe(violation));
        }
        return new Book(request.title(), request.author());
    }

    private static String describe(ConstraintViolation<BookRequest> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

    private static List<CSVRecord> parse(String csv) {
        List<CSVRecord> records = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            parser.forEach(records::add);
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
        return records;
    }

    private static String decode(byte[] csv, Charset charset) {
        try {
            // Unlike new String(...), fails on invalid bytes rather than replacing them
            String text = charset.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheets often start UTF-8 files with this mark
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The content is not valid " + charset);
        }
    }

}
