package org.example.library.book;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.example.library.MissingValueException;
import org.springframework.stereotype.Component;

/** Writes and reads books as CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    /** Comma separated, CRLF line ends, values quoted only when needed. Empty lines are ignored when reading. */
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;

    private static final char BYTE_ORDER_MARK = '\uFEFF';

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /**
     * Reads UTF-8 content. Fails if any line is invalid.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException if the content is invalid for another reason
     */
    List<BookRequest> read(InputStream content) {
        List<CSVRecord> records = parse(content);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record, books.size() + 1));
        }
        return books;
    }

    private static List<CSVRecord> parse(InputStream content) {
        // A decoder created this way rejects invalid UTF-8, instead of replacing it silently
        try (Reader reader = new BufferedReader(
                new InputStreamReader(content, StandardCharsets.UTF_8.newDecoder()))) {
            skipByteOrderMark(reader);
            return FORMAT.parse(reader).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("The content is not valid UTF-8 CSV");
        }
    }

    /** Spreadsheets add this mark at the start of the UTF-8 files they save. */
    private static void skipByteOrderMark(Reader reader) throws IOException {
        reader.mark(1);
        if (reader.read() != BYTE_ORDER_MARK) {
            reader.reset();
        }
    }

    private BookRequest toBook(CSVRecord record, int number) {
        if (record.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException("Book %d: expected %d values but found %d"
                    .formatted(number, IMPORT_HEADER.size(), record.size()));
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Book %d: expected %d values but found %d"
                    .formatted(number, IMPORT_HEADER.size(), record.size()));
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        var violations = validator.validate(book);
        if (!violations.isEmpty()) {
            String message = "Book %d: %s".formatted(number, describe(violations));
            boolean missing = violations.stream()
                    .anyMatch(violation -> violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
            throw missing ? new MissingValueException(message) : new InvalidCsvException(message);
        }
        return book;
    }

    private static String describe(Iterable<ConstraintViolation<BookRequest>> violations) {
        List<String> messages = new ArrayList<>();
        violations.forEach(violation -> messages.add(violation.getPropertyPath() + " " + violation.getMessage()));
        return messages.stream().sorted().collect(Collectors.joining(", "));
    }
}
