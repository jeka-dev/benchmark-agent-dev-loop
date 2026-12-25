package com.example.library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        StringBuilder out = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Reads the books to import; empty lines are skipped.
     *
     * @param charset the charset of the content, UTF-8 if null
     * @throws UnprocessableException if a title or an author is missing or blank
     * @throws BadRequestException if the content is invalid in any other way
     */
    public List<BookRequest> read(byte[] content, Charset charset) {
        List<CSVRecord> records = parse(decode(content, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be title,author");
        }
        return records.stream().skip(1).map(this::toBook).toList();
    }

    private BookRequest toBook(CSVRecord record) {
        String position = "Record " + record.getRecordNumber() + ": ";
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException(position + "expected only a title and an author");
        }
        // A line without a second column has no author, which the validation reports as missing.
        BookRequest book = new BookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        violations.stream().filter(BookCsv::isBlankValue).findFirst().ifPresent(violation -> {
            throw new UnprocessableException(position + describe(violation));
        });
        violations.stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException(position + describe(violation));
        });
        return book;
    }

    private static boolean isBlankValue(ConstraintViolation<?> violation) {
        return violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank;
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }

    private static List<CSVRecord> parse(String text) {
        try (CSVParser parser = CSVParser.parse(new StringReader(text), CSVFormat.DEFAULT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV");
        }
    }

    /** Decodes strictly, rather than importing garbled titles from a file in another encoding. */
    private static String decode(byte[] content, Charset charset) {
        if (content == null) {
            return "";
        }
        Charset actual = charset == null ? StandardCharsets.UTF_8 : charset;
        try {
            String text = actual.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The content is not valid " + actual);
        }
    }
}
