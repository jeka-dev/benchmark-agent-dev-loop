package com.example.library.book;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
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
     * Reads the books to import.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws BadRequestException if the content is not valid CSV, or if any of the books is otherwise invalid
     */
    List<BookRequest> read(byte[] content, Charset charset) {
        try (CSVParser parser = CSVParser.parse(decode(content, charset), FORMAT)) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
            }
            List<BookRequest> books = new ArrayList<>();
            while (records.hasNext()) {
                books.add(toBook(records.next()));
            }
            return books;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The content is not valid " + charset);
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private BookRequest toBook(CSVRecord row) {
        if (row.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record %d: expected %d values but found %d"
                    .formatted(row.getRecordNumber(), IMPORT_HEADER.size(), row.size()));
        }
        // A line without any comma has no author: validated below as a missing value.
        BookRequest book = new BookRequest(row.get(0), row.size() > 1 ? row.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        if (!violations.isEmpty()) {
            String message = "Record %d: %s".formatted(row.getRecordNumber(), violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", ")));
            boolean missingValue = violations.stream()
                    .anyMatch(violation -> violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
            throw missingValue ? new MissingValueException(message) : new BadRequestException(message);
        }
        return book;
    }

    /** Unlike {@code new String(...)}, fails on invalid bytes instead of silently corrupting the text. */
    private static String decode(byte[] content, Charset charset) throws CharacterCodingException {
        String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
        return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
    }
}
