package com.example.library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        var out = new StringBuilder();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses and validates the whole file, so that nothing is saved if any line is invalid. */
    public List<BookRequest> read(byte[] body) {
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(decode(body)))) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(IMPORT_HEADER)) {
                throw badRequest("The first line must be title,author");
            }
            var requests = new ArrayList<BookRequest>();
            while (records.hasNext()) {
                requests.add(toRequest(records.next()));
            }
            return requests;
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private BookRequest toRequest(CSVRecord record) {
        String line = "Record " + record.getRecordNumber();
        if (record.size() < IMPORT_HEADER.size()) {
            throw rejected(HttpStatus.UNPROCESSABLE_CONTENT, line + " has a missing value");
        }
        if (record.size() > IMPORT_HEADER.size()) {
            throw badRequest(line + " has too many values");
        }
        var request = new BookRequest(record.get(0), record.get(1));
        var violations = validator.validate(request);
        if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw rejected(HttpStatus.UNPROCESSABLE_CONTENT, line + " has a blank title or author");
        }
        if (!violations.isEmpty()) {
            throw badRequest(line + " has a too long title or author");
        }
        return request;
    }

    private static String decode(byte[] body) {
        if (body == null) {
            return "";
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet programs often start UTF-8 files with a byte order mark
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body must be UTF-8");
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return rejected(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException rejected(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
