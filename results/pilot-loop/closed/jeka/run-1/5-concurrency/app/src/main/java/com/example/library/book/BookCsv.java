package com.example.library.book;

import com.example.library.BadRequestException;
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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Reads and writes books as CSV (RFC 4180), in UTF-8.
 */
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
     * Reads all the books, or fails if any of them is invalid.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws BadRequestException if the CSV is invalid for any other reason
     */
    List<Book> read(byte[] csv) {
        try (CSVParser parser = CSVParser.parse(decode(csv), CSVFormat.DEFAULT)) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
            }
            List<Book> books = new ArrayList<>();
            while (records.hasNext()) {
                books.add(toBook(records.next()));
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private Book toBook(CSVRecord record) {
        String location = "Record " + record.getRecordNumber() + ": ";
        if (record.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException(location + "expected a title and an author");
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(location + "expected only a title and an author");
        }
        // Same rules as for a book created from JSON
        BookRequest request = new BookRequest(record.get(0), record.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        violations.stream().filter(BookCsv::isBlankValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(location + describe(violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(location + describe(violation));
        });
        return new Book(request.title(), request.author());
    }

    private static boolean isBlankValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

    /** Fails on invalid UTF-8, rather than importing corrupted text. Spreadsheets often add a byte order mark. */
    private static String decode(byte[] csv) throws IOException {
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
        return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
    }

}
