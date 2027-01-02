package com.example.library.book;

import com.example.library.error.BadRequestException;
import jakarta.validation.Validator;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/** Converts books to and from CSV. */
@Component
class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final char BYTE_ORDER_MARK = '\uFEFF';

    private final Validator validator;

    BookCsv(Validator validator) {
        this.validator = validator;
    }

    String write(List<BookResponse> books) {
        StringWriter out = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    /** Reads every book, applying the same rules as for a book created on its own. */
    List<CreateBookRequest> read(InputStream in, Charset charset) {
        // A decoder (rather than the charset) makes undecodable bytes an error instead of replacing them.
        try (Reader reader = new BufferedReader(new InputStreamReader(in, charset.newDecoder()))) {
            skipByteOrderMark(reader);
            try (CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {
                Iterator<CSVRecord> records = parser.iterator();
                if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                    throw new BadRequestException("The first line must be: title,author");
                }
                List<CreateBookRequest> books = new ArrayList<>();
                while (records.hasNext()) {
                    books.add(toBook(records.next()));
                }
                return books;
            }
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("The body is not valid " + charset + " CSV");
        }
    }

    private CreateBookRequest toBook(CSVRecord record) {
        if (record.size() != IMPORT_HEADER.size()) {
            throw new BadRequestException("Record %d must have %d values but has %d"
                    .formatted(record.getRecordNumber(), IMPORT_HEADER.size(), record.size()));
        }
        CreateBookRequest book = new CreateBookRequest(record.get(0), record.get(1));
        validator.validate(book).stream().findFirst().ifPresent(violation -> {
            throw new BadRequestException("Record %d: %s %s"
                    .formatted(record.getRecordNumber(), violation.getPropertyPath(), violation.getMessage()));
        });
        return book;
    }

    /** Spreadsheet applications often start UTF-8 files with a byte order mark. */
    private static void skipByteOrderMark(Reader reader) throws IOException {
        reader.mark(1);
        if (reader.read() != BYTE_ORDER_MARK) {
            reader.reset();
        }
    }
}
