package org.example.library.book;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.example.library.error.BadRequestException;
import org.example.library.error.MissingValueException;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final String[] EXPORT_HEADER = {"id", "title", "author", "available"};
    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord((Object[]) EXPORT_HEADER);
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // cannot happen when writing to memory
        }
        return csv.toString();
    }

    /** Reads all the books, or throws {@link MissingValueException} or {@link BadRequestException} at the first invalid line. */
    List<Book> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(decode(csv, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be '" + String.join(",", IMPORT_HEADER) + "'");
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private Book toBook(CSVRecord record) {
        // The header is record 1
        String location = "Book " + (record.getRecordNumber() - 1) + ": ";
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(location + "expected a title and an author, found "
                    + record.size() + " values");
        }
        BookRequest request = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = location + violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            throw violations.stream().anyMatch(BookCsv::isMissingValue)
                    ? new MissingValueException(message)
                    : new BadRequestException(message);
        }
        return new Book(request.title(), request.author());
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVFormat.DEFAULT.parse(new StringReader(csv))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private static String decode(byte[] bytes, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text; // byte order mark, as written by Excel
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset);
        }
    }
}
