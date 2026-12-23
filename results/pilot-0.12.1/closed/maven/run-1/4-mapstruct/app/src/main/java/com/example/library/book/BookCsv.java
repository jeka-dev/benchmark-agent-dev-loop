package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.UnprocessableContentException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.Comparator;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .setRecordSeparator('\n')
            .get();

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /**
     * Reads the books to import, applying the same rules as for a book created on its own.
     *
     * @throws UnprocessableContentException if a title or an author is missing or blank
     * @throws BadRequestException if the content is invalid in any other way
     */
    public List<BookRequest> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    /** Decodes strictly, so that a wrong encoding is reported instead of storing garbled text. */
    private static String decode(byte[] content, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Spreadsheets commonly start UTF-8 files with a byte order mark
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The content is not valid " + charset.name());
        }
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(csv, CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("The content is not valid CSV");
        }
    }

    private BookRequest toBook(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(describe(
                    record, "expected " + IMPORT_HEADER.size() + " values but found " + record.size()));
        }
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        // Missing values are reported first, as they determine the status
        validator.validate(book).stream().min(Comparator.comparing(v -> !isMissingValue(v))).ifPresent(violation -> {
            String reason = describe(record, violation.getPropertyPath() + " " + violation.getMessage());
            throw isMissingValue(violation)
                    ? new UnprocessableContentException(reason)
                    : new BadRequestException(reason);
        });
        return book;
    }

    private static boolean isMissingValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(CSVRecord record, String problem) {
        // The header is record 1
        return "Book " + (record.getRecordNumber() - 1) + ": " + problem;
    }
}
