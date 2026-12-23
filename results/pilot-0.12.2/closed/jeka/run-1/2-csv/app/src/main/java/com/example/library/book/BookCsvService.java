package com.example.library.book;

import com.example.library.BadRequestException;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

@Service
class BookCsvService {

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .setRecordSeparator('\n')
            .get();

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
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Imports all the books, or none if any line is invalid. Returns the number of imported books. */
    int importBooks(String csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            imported.add(toBook(record));
        }
        books.saveAll(imported); // in a single transaction
        return imported.size();
    }

    private static List<CSVRecord> parse(String csv) {
        // Excel starts UTF-8 files with a byte order mark
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage(), e);
        }
    }

    private Book toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + " must have "
                    + IMPORT_HEADER.size() + " values");
        }
        // Same rules as for POST /books
        CreateBookRequest request = new CreateBookRequest(record.get(0), record.get(1));
        if (!validator.validate(request).isEmpty()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + " has an invalid title or author");
        }
        return new Book(request.title(), request.author());
    }

}
