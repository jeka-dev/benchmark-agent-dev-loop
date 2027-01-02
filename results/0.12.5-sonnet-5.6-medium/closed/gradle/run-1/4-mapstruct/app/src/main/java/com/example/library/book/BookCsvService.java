package com.example.library.book;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BookCsvService {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int MAX_LENGTH = 255;

    private final BookRepository books;

    public BookCsvService(BookRepository books) {
        this.books = books;
    }

    public String exportBooks() {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.RFC4180)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Imports all books or, if anything in the file is invalid, none of them. */
    @Transactional
    public int importBooks(byte[] csv) {
        List<CSVRecord> records = parse(decode(csv));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be: title,author");
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            String line = "Record " + record.getRecordNumber();
            if (record.size() > IMPORT_HEADER.size()) {
                throw badRequest(line + ": expected 2 values");
            }
            // A short line, including an empty one, lacks a value.
            if (record.size() < IMPORT_HEADER.size() || record.get(0).isBlank() || record.get(1).isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        line + ": title and author must not be missing or blank");
            }
            String title = record.get(0);
            String author = record.get(1);
            if (title.length() > MAX_LENGTH || author.length() > MAX_LENGTH) {
                throw badRequest(line + ": value is longer than " + MAX_LENGTH);
            }
            imported.add(new Book(title, author));
        }
        return books.saveAll(imported).size();
    }

    private static String decode(byte[] csv) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        // RFC4180 keeps blank lines, so they are rejected rather than silently skipped.
        try (var parser = CSVFormat.RFC4180.parse(new StringReader(text))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
