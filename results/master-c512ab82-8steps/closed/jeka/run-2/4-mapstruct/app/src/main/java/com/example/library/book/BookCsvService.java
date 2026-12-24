package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.MissingValueException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.Reader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
class BookCsvService {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final int BYTE_ORDER_MARK = 0xFEFF;

    private final BookRepository books;
    private final Validator validator;

    BookCsvService(BookRepository books, Validator validator) {
        this.books = books;
        this.validator = validator;
    }

    String exportBooks() {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books.findAll(Sort.by("id"))) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Imports all the books or, if any line is invalid, none of them. Returns the number of imported books. */
    int importBooks(byte[] csv) {
        List<CSVRecord> records = parse(csv);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be 'title,author'");
        }
        List<Book> imported = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            imported.add(toBook(record));
        }
        return books.saveAll(imported).size(); // saveAll runs in a single transaction
    }

    private Book toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + " has more than 2 values");
        }
        BookRequest request = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        var violations = validator.validate(request);
        if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw new MissingValueException("Record " + record.getRecordNumber() + " has no title or no author");
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException("Record " + record.getRecordNumber() + " has an invalid title or author");
        }
        return new Book(request.title(), request.author());
    }

    private static List<CSVRecord> parse(byte[] csv) {
        // Unlike a Charset, a CharsetDecoder makes the reader fail on invalid UTF-8 instead of replacing characters
        try (Reader reader = new InputStreamReader(
                new ByteArrayInputStream(csv), StandardCharsets.UTF_8.newDecoder())) {
            return parse(reader);
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("The body is not valid UTF-8 encoded CSV", e);
        }
    }

    private static List<CSVRecord> parse(Reader reader) throws IOException {
        // Spreadsheets often start UTF-8 files with a byte order mark
        PushbackReader content = new PushbackReader(reader);
        int first = content.read();
        if (first != -1 && first != BYTE_ORDER_MARK) {
            content.unread(first);
        }
        try (CSVParser parser = CSVFormat.DEFAULT.parse(content)) {
            return parser.getRecords();
        }
    }
}
