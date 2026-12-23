package library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import library.LibraryController.BookRequest;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Set;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setRecordSeparator('\n').get();

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Reads the books to create, which follow the same rules as the ones created one by one. */
    List<BookRequest> read(byte[] csv, Charset charset) {
        List<CSVRecord> records = parse(csv, charset);
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new InvalidCsvException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    private static List<CSVRecord> parse(byte[] csv, Charset charset) {
        try {
            // A decoder, unlike a charset, rejects malformed input instead of replacing it
            String text = charset.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
            // Spreadsheets may start UTF-8 files with a byte order mark
            if (text.startsWith(BYTE_ORDER_MARK)) {
                text = text.substring(1);
            }
            try (CSVParser parser = CSVParser.parse(text, FORMAT)) {
                return parser.getRecords();
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV", e);
        }
    }

    private BookRequest toBook(CSVRecord record) {
        String name = "Record " + record.getRecordNumber();
        if (record.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException(name + " has more than " + IMPORT_HEADER.size() + " values");
        }
        if (record.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException(name + " has no author");
        }
        BookRequest book = new BookRequest(record.get(0), record.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        if (violations.stream().anyMatch(BookCsv::isMissingValue)) {
            throw new MissingValueException(name + " has a blank title or author");
        }
        if (!violations.isEmpty()) {
            throw new InvalidCsvException(name + " has an invalid title or author");
        }
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

}
