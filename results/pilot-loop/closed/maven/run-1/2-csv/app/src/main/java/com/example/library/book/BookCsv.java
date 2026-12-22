package com.example.library.book;

import com.example.library.BadRequestException;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV (RFC 4180). */
@Component
class BookCsv {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT;
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Applies the same validation rules as the creation of a single book. */
    List<CreateBookRequest> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(decode(csv, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        List<CreateBookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record, books.size() + 1));
        }
        return books;
    }

    private CreateBookRequest toBook(CSVRecord record, int position) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException("Book %d: expected %d values but found %d"
                    .formatted(position, IMPORT_HEADER.size(), record.size()));
        }
        CreateBookRequest book = new CreateBookRequest(record.get(0), record.get(1));
        String errors = validator.validate(book).stream()
                .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        if (!errors.isEmpty()) {
            throw new BadRequestException("Book %d: %s".formatted(position, errors));
        }
        return book;
    }

    private static String decode(byte[] csv, Charset charset) {
        try {
            // Unlike new String(...), fails on invalid input instead of silently corrupting it
            String text = charset.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheets commonly start their UTF-8 files with a byte order mark
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset);
        }
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, FORMAT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }
}
