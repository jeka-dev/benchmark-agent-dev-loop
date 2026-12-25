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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
class BookCsvService {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private final BookRepository books;
    private final Validator validator;

    BookCsvService(BookRepository books, Validator validator) {
        this.books = books;
        this.validator = validator;
    }

    byte[] exportBooks() {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Validates every record before saving; saveAll then runs in a single transaction. */
    int importBooks(byte[] body) {
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: title,author");
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            imported.add(toBook(record));
        }
        books.saveAll(imported);
        return imported.size();
    }

    private Book toBook(CSVRecord record) {
        String prefix = "Record " + record.getRecordNumber();
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(prefix + " must have exactly 2 values");
        }
        // A record that is too short lacks its author, which validation reports as a missing value.
        BookRequest request = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = prefix + ": " + violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            boolean missingValue = violations.stream().anyMatch(violation ->
                    violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
            throw missingValue ? new MissingValueException(message) : new BadRequestException(message);
        }
        return new Book(request.title(), request.author());
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private static String decode(byte[] body) {
        try {
            // Unlike new String(...), a new decoder rejects malformed input instead of replacing it.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet applications often write a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body must be UTF-8");
        }
    }
}
