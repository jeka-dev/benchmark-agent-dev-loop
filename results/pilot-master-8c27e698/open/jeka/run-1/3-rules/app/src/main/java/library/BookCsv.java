package library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import library.BookController.BookRequest;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** Converts books to and from CSV (RFC 4180). */
@Component
class BookCsv {

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .get();

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads all the books, or fails if any line is invalid: with a {@link MissingValueException} if a value is
     * missing or blank, with a {@link BadRequestException} otherwise.
     */
    List<BookRequest> read(String csv) {
        // Spreadsheets often write a byte order mark at the start of UTF-8 files
        String content = csv.startsWith(BYTE_ORDER_MARK) ? csv.substring(1) : csv;
        try (CSVParser parser = CSVParser.parse(content, CSVFormat.DEFAULT)) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw new BadRequestException("The first line must be: " + String.join(",", IMPORT_HEADER));
            }
            List<BookRequest> books = new ArrayList<>();
            while (records.hasNext()) {
                books.add(toBook(records.next()));
            }
            return books;
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private BookRequest toBook(CSVRecord record) {
        long bookNumber = record.getRecordNumber() - 1; // the header is the first record
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Book %d: expected %d values but found %d"
                    .formatted(bookNumber, IMPORT_HEADER.size(), record.size()));
        }
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        // Missing values take precedence, as in JSON requests
        violations.stream().filter(BookCsv::isBlankValue).findFirst().ifPresent(violation -> {
            throw new MissingValueException(message(bookNumber, violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(message(bookNumber, violation));
        });
        return book;
    }

    private static boolean isBlankValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String message(long bookNumber, ConstraintViolation<?> violation) {
        return "Book %d: %s %s".formatted(bookNumber, violation.getPropertyPath(), violation.getMessage());
    }

}
