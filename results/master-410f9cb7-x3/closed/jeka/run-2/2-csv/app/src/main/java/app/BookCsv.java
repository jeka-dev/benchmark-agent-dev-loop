package app;

import app.LibraryController.BookRequest;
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

/** Reads and writes books as CSV. */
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
     * Reads the books to create. Empty lines are ignored.
     *
     * @throws InvalidCsvException if any line is invalid.
     */
    List<BookRequest> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be 'title,author'");
        }
        List<BookRequest> books = new ArrayList<>();
        for (CSVRecord record : records.subList(1, records.size())) {
            books.add(toBook(record));
        }
        return books;
    }

    private BookRequest toBook(CSVRecord record) {
        String location = "Book " + (record.getRecordNumber() - 1) + ": ";
        if (record.size() != IMPORT_HEADER.size()) {
            throw new InvalidCsvException(location + "expected 2 values but found " + record.size());
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        // Same rules as for the creation of a single book
        validator.validate(book).stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException(location + violation.getPropertyPath() + " " + violation.getMessage());
        });
        return book;
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
    }

    /** Fails on bytes invalid in the charset, rather than importing altered titles. */
    private static String decode(byte[] content, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheets often start UTF-8 files with this mark
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The content is not valid " + charset);
        }
    }

}
