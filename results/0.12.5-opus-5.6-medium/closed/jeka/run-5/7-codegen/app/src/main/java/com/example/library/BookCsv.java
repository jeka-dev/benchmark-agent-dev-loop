package com.example.library;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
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

    private static final CSVFormat EXPORT_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader("id", "title", "author", "available")
            .get();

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
     * Reads all the books, ignoring empty lines.
     *
     * @throws MissingValueException if a title or an author is missing or blank
     * @throws InvalidCsvException if anything else in the content is invalid
     */
    public List<BookRequest> read(byte[] content, Charset charset) {
        List<BookRequest> books = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(decode(content, charset), CSVFormat.DEFAULT)) {
            boolean header = true;
            for (CSVRecord line : parser) {
                if (header) {
                    if (!line.toList().equals(IMPORT_HEADER)) {
                        throw new InvalidCsvException("The first line must be 'title,author'");
                    }
                    header = false;
                } else {
                    books.add(toBook(line));
                }
            }
            if (header) {
                throw new InvalidCsvException("The first line must be 'title,author'");
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Malformed CSV: " + e.getMessage());
        }
        return books;
    }

    private BookRequest toBook(CSVRecord line) {
        long bookNumber = line.getRecordNumber() - 1; // the header is the first record
        if (line.size() < IMPORT_HEADER.size()) {
            throw new MissingValueException("Book " + bookNumber + ": author is missing");
        }
        if (line.size() > IMPORT_HEADER.size()) {
            throw new InvalidCsvException("Book " + bookNumber + ": expected 2 values but found " + line.size());
        }
        BookRequest book = new BookRequest(line.get(0), line.get(1));
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(book);
        for (ConstraintViolation<BookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(describe(bookNumber, violation));
            }
        }
        for (ConstraintViolation<BookRequest> violation : violations) {
            throw new InvalidCsvException(describe(bookNumber, violation));
        }
        return book;
    }

    private static String describe(long bookNumber, ConstraintViolation<BookRequest> violation) {
        return "Book " + bookNumber + ": " + violation.getPropertyPath() + " " + violation.getMessage();
    }

    /** Rejects bytes invalid in the charset, rather than importing corrupted text. */
    private static String decode(byte[] content, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text; // byte order mark, added by Excel
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("The content is not valid " + charset);
        }
    }
}
