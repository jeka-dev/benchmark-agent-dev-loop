package app;

import app.LibraryController.BookRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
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
import java.util.Set;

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
     * @throws MissingValueException if a title or an author is missing or blank.
     * @throws InvalidCsvException if the content is invalid otherwise.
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
        if (record.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException(location + "author is missing");
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(location + "expected 2 values but found " + record.size());
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        // Same rules as for the creation of a single book
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        violations.stream().filter(BookCsv::isMissingValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(location + describe(violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new InvalidCsvException(location + describe(violation));
        });
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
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
