package com.example.library.book;

import com.example.library.error.InvalidCsvException;
import com.example.library.error.MissingValueException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Iterator;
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

    @Transactional(readOnly = true)
    public String exportBooks() {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return csv.toString();
    }

    /** Imports all the books, or none of them if any line is invalid. */
    @Transactional
    public ImportResponse importBooks(String csv) {
        List<Book> imported = parse(csv);
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }

    private List<Book> parse(String csv) {
        // Spreadsheets commonly start UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw new InvalidCsvException("The first line must be: " + String.join(",", IMPORT_HEADER));
            }
            List<Book> result = new ArrayList<>();
            while (records.hasNext()) {
                result.add(toBook(records.next()));
            }
            return result;
        } catch (IOException | UncheckedIOException ex) {
            throw new InvalidCsvException("Malformed CSV: " + ex.getMessage());
        }
    }

    private Book toBook(CSVRecord line) {
        // The header is record 1
        String location = "Record " + line.getRecordNumber() + ": ";
        if (line.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(location + "expected 2 values but found " + line.size());
        }
        // A line that is too short lacks its author, which validation reports as a missing value
        BookRequest book = new BookRequest(line.get(0), line.size() > 1 ? line.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        for (ConstraintViolation<BookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(location + describe(violation));
            }
        }
        if (!violations.isEmpty()) {
            throw new InvalidCsvException(location + describe(violations.iterator().next()));
        }
        return new Book(book.title(), book.author());
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }
}
