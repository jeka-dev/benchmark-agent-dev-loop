package com.example.library.book;

import com.example.library.BadRequestException;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts books to and from CSV (RFC 4180).
 */
@Component
class BookCsv {

    private static final String[] EXPORT_HEADER = {"id", "title", "author", "available"};
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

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
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads all the books, or fails with a {@link BadRequestException} if any line is invalid.
     */
    List<Book> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private Book toBook(CSVRecord record) {
        // The header is record 1, so the first book is record 2
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": expected "
                    + IMPORT_HEADER.size() + " values but found " + record.size());
        }
        // Same rules as for a book created with JSON
        BookRequest request = new BookRequest(record.get(0), record.get(1));
        validator.validate(request).stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": "
                    + violation.getPropertyPath() + " " + violation.getMessage());
        });
        return new Book(request.title(), request.author());
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private static String decode(byte[] content, Charset charset) {
        try {
            // Unlike new String(...), fails on invalid bytes instead of silently replacing them
            String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The content is not valid " + charset);
        }
    }

}
