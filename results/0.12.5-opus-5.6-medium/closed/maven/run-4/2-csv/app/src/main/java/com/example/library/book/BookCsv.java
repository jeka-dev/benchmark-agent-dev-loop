package com.example.library.book;

import com.example.library.BadRequestException;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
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

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .setRecordSeparator('\n')
            .get();
    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, EXPORT_FORMAT)) {
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /**
     * Parses the whole file, applying the same rules as {@code POST /books} to every line.
     *
     * @param charset the charset declared by the client, or null for UTF-8
     * @throws BadRequestException if any part of the file is invalid
     */
    List<BookRequest> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(csv, charset == null ? StandardCharsets.UTF_8 : charset);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be: title,author");
        }
        List<BookRequest> requests = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            requests.add(toRequest(record));
        }
        return requests;
    }

    private static List<CSVRecord> parse(byte[] csv, Charset charset) {
        try {
            // Unlike new String(...), a fresh decoder rejects bytes that are invalid in the charset.
            String text = charset.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            if (text.startsWith(BYTE_ORDER_MARK)) { // written by Excel
                text = text.substring(1);
            }
            try (CSVParser parser = CSVParser.parse(text, CSVFormat.DEFAULT)) {
                return parser.getRecords();
            }
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("The body is not valid " + charset + " CSV");
        }
    }

    private BookRequest toRequest(CSVRecord record) {
        String prefix = "Record " + record.getRecordNumber() + ": ";
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException(prefix + "expected 2 values, found " + record.size());
        }
        BookRequest request = new BookRequest(record.get(0), record.get(1));
        validator.validate(request).stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(prefix + violation.getPropertyPath() + " " + violation.getMessage());
        });
        return request;
    }
}
