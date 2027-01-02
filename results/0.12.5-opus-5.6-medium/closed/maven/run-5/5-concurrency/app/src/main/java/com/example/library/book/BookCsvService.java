package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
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
public class BookCsvService {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setRecordSeparator('\n').get();
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final BookRepository books;
    private final Validator validator;

    public BookCsvService(BookRepository books, Validator validator) {
        this.books = books;
        this.validator = validator;
    }

    public String exportBooks() {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Imports all the books, or none of them if any record is invalid. */
    public int importBooks(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            imported.add(toBook(record));
        }
        // saveAll runs in a single transaction
        return books.saveAll(imported).size();
    }

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets often start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(new StringReader(content), FORMAT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private Book toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record %d: expected %d values but found %d"
                    .formatted(record.getRecordNumber(), IMPORT_HEADER.size(), record.size()));
        }
        String author = record.size() > 1 ? record.get(1) : null;
        // Same rules as for a book created through POST /books
        CreateBookRequest request = new CreateBookRequest(record.get(0), author);
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(request);
        for (ConstraintViolation<CreateBookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(describe(record, violation));
            }
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(describe(record, violations.iterator().next()));
        }
        return new Book(request.title(), request.author());
    }

    private static String describe(CSVRecord record, ConstraintViolation<?> violation) {
        return "Record %d: %s %s".formatted(
                record.getRecordNumber(), violation.getPropertyPath(), violation.getMessage());
    }
}
