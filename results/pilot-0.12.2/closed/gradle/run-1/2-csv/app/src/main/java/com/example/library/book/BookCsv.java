package com.example.library.book;

import com.example.library.BadRequestException;
import jakarta.validation.Validator;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final char BYTE_ORDER_MARK = '\uFEFF';

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    byte[] write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Reads every book, or fails with a 400 if any part of the content is invalid. */
    List<Book> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(content, charset);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: title,author");
        }
        List<Book> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private static List<CSVRecord> parse(byte[] content, Charset charset) {
        // A decoder created this way reports invalid bytes instead of silently replacing them.
        try (Reader reader = skipByteOrderMark(
                        new InputStreamReader(new ByteArrayInputStream(content), charset.newDecoder()));
                CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    /** Spreadsheets such as Excel start their UTF-8 CSV files with a byte order mark. */
    private static Reader skipByteOrderMark(Reader source) throws IOException {
        PushbackReader reader = new PushbackReader(source);
        int first = reader.read();
        if (first != -1 && first != BYTE_ORDER_MARK) {
            reader.unread(first);
        }
        return reader;
    }

    private Book toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + " must have 2 values: title,author");
        }
        // Same rules as for a book created through POST /books.
        CreateBookRequest request = new CreateBookRequest(record.get(0), record.get(1));
        validator.validate(request).stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException("Record " + record.getRecordNumber() + ": "
                    + violation.getPropertyPath() + " " + violation.getMessage());
        });
        return new Book(request.title(), request.author());
    }
}
