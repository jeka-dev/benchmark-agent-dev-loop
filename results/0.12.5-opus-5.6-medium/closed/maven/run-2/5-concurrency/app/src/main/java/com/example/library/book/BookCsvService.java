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
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
class BookCsvService {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final BookRepository books;
    private final Validator validator;

    BookCsvService(BookRepository books, Validator validator) {
        this.books = books;
        this.validator = validator;
    }

    String exportBooks() {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Imports all the books, or none: every record is checked before the single, transactional save. */
    int importBooks(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            imported.add(toBook(record));
        }
        books.saveAll(imported);
        return imported.size();
    }

    private Book toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record %d: expected %d values but found %d"
                    .formatted(record.getRecordNumber(), IMPORT_HEADER.size(), record.size()));
        }
        // Same rules as POST /books. A line that is too short has no author.
        CreateBookRequest book = new CreateBookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(book);
        violations.stream().filter(BookCsvService::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(describe(record, violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(describe(record, violation));
        });
        return new Book(book.title(), book.author());
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(CSVRecord record, ConstraintViolation<?> violation) {
        return "Record %d: %s %s"
                .formatted(record.getRecordNumber(), violation.getPropertyPath(), violation.getMessage());
    }

    private static String decode(byte[] content, Charset charset) {
        try {
            // Unlike new String(...), a new decoder reports malformed input instead of replacing it
            String csv = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheets commonly start UTF-8 files with a byte order mark
            return csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset);
        }
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(new StringReader(csv), CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("The body is not valid CSV");
        }
    }
}
