package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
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
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookCsvService {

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

    /** Imports all the books, or none if any record is invalid. */
    @Transactional
    public int importBooks(String csv) {
        List<CSVRecord> records = parse(csv);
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

    private static List<CSVRecord> parse(String csv) {
        // Spreadsheets often start UTF-8 files with a byte order mark.
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private Book toBook(CSVRecord record) {
        String name = "Record " + record.getRecordNumber();
        if (record.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException(name + " has no author");
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(name + " has more than a title and an author");
        }
        // Same rules as POST /books.
        BookRequest request = new BookRequest(record.get(0), record.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        if (violations.stream().anyMatch(BookCsvService::isBlankValue)) {
            throw new MissingValueException(name + " has a blank title or author");
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(name + " has a too long title or author");
        }
        return new Book(request.title(), request.author());
    }

    private static boolean isBlankValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }
}
