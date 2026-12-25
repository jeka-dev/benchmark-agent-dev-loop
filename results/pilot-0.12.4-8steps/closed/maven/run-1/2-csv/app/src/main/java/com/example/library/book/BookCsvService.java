package com.example.library.book;

import com.example.library.BadRequestException;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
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

    /** Imports all the books, or none: every record is checked before anything is saved. */
    int importBooks(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(decode(csv, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            imported.add(toBook(record));
        }
        books.saveAll(imported); // runs in a single transaction
        return imported.size();
    }

    private Book toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": expected "
                    + IMPORT_HEADER.size() + " values but found " + record.size());
        }
        // Same rules as for POST /books
        BookRequest request = new BookRequest(record.get(0), record.get(1));
        validator.validate(request).stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": "
                    + violation.getPropertyPath() + " " + violation.getMessage());
        });
        return new Book(request.title(), request.author());
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVFormat.DEFAULT.parse(new StringReader(csv))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    private static String decode(byte[] bytes, Charset charset) {
        try {
            // A new decoder rejects invalid input, instead of silently replacing characters
            String text = charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            // Spreadsheets often write a byte order mark first
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset.name());
        }
    }
}
